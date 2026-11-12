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
    p.add_argument('--abi', choices=('arm64-v8a', 'x86_64'), action='append')
    p.add_argument('--rustup-home', type=pathlib.Path)
    p.add_argument('--cargo-home', type=pathlib.Path)
    args = p.parse_args()
    work, upstream = args.work_dir.resolve(), args.upstream_dir.resolve()
    prepare(upstream, work)
    env = os.environ.copy()
    if args.rustup_home: env['RUSTUP_HOME'] = str(args.rustup_home.resolve())
    if args.cargo_home: env['CARGO_HOME'] = str(args.cargo_home.resolve())
    host = 'windows-x86_64' if os.name == 'nt' else 'darwin-x86_64' if __import__('sys').platform == 'darwin' else 'linux-x86_64'
    tools = args.ndk.resolve() / 'toolchains/llvm/prebuilt' / host / 'bin'
    env['PATH'] = str(tools) + os.pathsep + env['PATH']
    env['CARGO_TARGET_DIR'] = str(work / 'target')
    for abi in args.abi or ('arm64-v8a', 'x86_64'):
        triple = ('aarch64' if abi == 'arm64-v8a' else 'x86_64') + '-linux-android'
        compiler = triple + '23-clang' + ('.cmd' if os.name == 'nt' else '')
        env['CARGO_TARGET_' + triple.upper().replace('-', '_') + '_LINKER'] = compiler
        env['CC_' + triple.replace('-', '_')] = compiler
        env['AR_' + triple.replace('-', '_')] = 'llvm-ar' + ('.exe' if os.name == 'nt' else '')
        subprocess.run(['cargo', '+1.98.0', 'build', '--manifest-path', str(work / 'Cargo.toml'), '--target', triple, '--release', '--lib', '--locked', '-j', '4'], env=env, check=True)
        target = work / 'jniLibs' / abi
        target.mkdir(parents=True, exist_ok=True)
        shutil.copy2(work / 'target' / triple / 'release/libjiakan_ysp_demo.so', target)
    print('providerNativeDir=' + str(work / 'jniLibs'))


if __name__ == '__main__': main()
