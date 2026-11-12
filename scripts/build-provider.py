"""Build the pinned Android provider adapter from explicit third-party source and toolchains."""
import argparse
import hashlib
import json
import os
import pathlib
import shutil
import subprocess

ROOT = pathlib.Path(__file__).resolve().parents[1]


def prepare(upstream, work):
    manifest = json.loads((ROOT / 'publishing/yangshipin-runtime-sources.json').read_text(encoding='utf8'))
    if work == ROOT or work in ROOT.parents or work == upstream or work in upstream.parents:
        raise ValueError('work directory must be isolated from project and upstream roots')
    for name, digest in manifest['files'].items():
        if hashlib.sha256((upstream / name).read_bytes()).hexdigest() != digest:
            raise ValueError('Pinned upstream source mismatch: ' + name)
    (work / 'src').mkdir(parents=True, exist_ok=True)
    (work / 'assets').mkdir(exist_ok=True)
    for name in manifest['files']:
        source = upstream / name
        destination = work / ('src' if '/src/' in name else 'assets') / source.name
        shutil.copy2(source, destination)
    for name in ('Cargo.toml', 'Cargo.lock'):
        shutil.copy2(ROOT / 'native/yangshipin' / name, work / name)
    shutil.copy2(ROOT / 'native/yangshipin/lib.rs', work / 'src/lib.rs')


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--upstream-dir', type=pathlib.Path, required=True)
    p.add_argument('--work-dir', type=pathlib.Path, required=True)
    p.add_argument('--ndk', type=pathlib.Path, required=True)
    p.add_argument('--abi', choices=('arm64-v8a', 'x86_64','armeabi-v7a','x86'), action='append')
    p.add_argument('--target-dir',type=pathlib.Path,help='Optional external Cargo cache directory')
    p.add_argument('--rustup-home', type=pathlib.Path)
    p.add_argument('--cargo-home', type=pathlib.Path)
    args = p.parse_args()
    work, upstream = args.work_dir.resolve(), args.upstream_dir.resolve()
    if work == ROOT or work in ROOT.parents or work == upstream or work in upstream.parents:
        raise ValueError('work directory must be isolated from project and upstream roots')
    env = os.environ.copy()
    if args.rustup_home: env['RUSTUP_HOME'] = str(args.rustup_home.resolve())
    if args.cargo_home: env['CARGO_HOME'] = str(args.cargo_home.resolve())
    host = 'windows-x86_64' if os.name == 'nt' else 'darwin-x86_64' if __import__('sys').platform == 'darwin' else 'linux-x86_64'
    tools = args.ndk.resolve() / 'toolchains/llvm/prebuilt' / host / 'bin'
    env['PATH'] = str(tools) + os.pathsep + env['PATH']
    cache=args.target_dir.resolve() if args.target_dir else work/'target'
    env['CARGO_TARGET_DIR'] = str(cache)
    triples={'arm64-v8a':('aarch64-linux-android','aarch64-linux-android'), 'x86_64':('x86_64-linux-android','x86_64-linux-android'),
             'armeabi-v7a':('armv7-linux-androideabi','armv7a-linux-androideabi'),'x86':('i686-linux-android','i686-linux-android')}
    for abi in args.abi or ('armeabi-v7a','arm64-v8a', 'x86_64'):
        build=work/abi
        prepare(upstream,build)
        interpreter=abi in ('armeabi-v7a','x86')
        if interpreter:
            from wasmi_adaptation import adapt
            adapt(build)
        triple,clang = triples[abi]
        compiler = clang + '23-clang' + ('.cmd' if os.name == 'nt' else '')
        env['CARGO_TARGET_' + triple.upper().replace('-', '_') + '_LINKER'] = compiler
        env['CC_' + triple.replace('-', '_')] = compiler
        env['AR_' + triple.replace('-', '_')] = 'llvm-ar' + ('.exe' if os.name == 'nt' else '')
        command=['cargo', '+1.98.0', 'build', '--manifest-path', str(build / 'Cargo.toml'), '--target', triple, '--release', '--lib', '--locked', '-j', '4']
        if interpreter:command+=['--no-default-features','--features','interpreter']
        subprocess.run(command, env=env, check=True)
        target = work / 'jniLibs' / abi
        target.mkdir(parents=True, exist_ok=True)
        shutil.copy2(cache / triple / 'release/libjiakan_ysp_demo.so', target)
    print('providerNativeDir=' + str(work / 'jniLibs'))


if __name__ == '__main__': main()
