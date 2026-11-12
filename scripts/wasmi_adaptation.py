"""Apply the armv7 interpreter API adaptation to hash-verified build copies only."""
import pathlib
import re


def adapt(work):
    for name in ('cmg.rs','sdk.rs','ticket.rs'):
        path=pathlib.Path(work)/'src'/name
        code=path.read_text(encoding='utf8').replace('wasmtime::','wasmi::')
        code=code.replace('Memory, Ref, Store','Memory, Val, Store').replace('Ref::Func(None)','Val::FuncRef(wasmi::FuncRef::null())')
        code=code.replace('Module::from_binary','Module::new').replace('wasmi::RefType::FUNCREF','wasmi::core::ValType::FuncRef')
        code=code.replace('wasmi::ValType::I32','wasmi::core::ValType::I32')
        code=code.replace('linker.define(&mut store, ','linker.define(')
        code=re.sub(r'(linker\.instantiate\(&mut store, (?:&module|module)\)\?)',r'\1.start(&mut store)?',code)
        code=code.replace('wasmi::MemoryType::new(INITIAL_PAGES, Some(MAX_PAGES))','wasmi::MemoryType::new(INITIAL_PAGES, Some(MAX_PAGES))?')
        code=code.replace('wasmi::MemoryType::new(256, Some(256))','wasmi::MemoryType::new(256, Some(256))?')
        code=code.replace('memory.data_size(&caller)','memory.data(&caller).len()').replace('self.memory.data_size(&self.store)','self.memory.data(&self.store).len()')
        code=code.replace('memory.data_size(&mut *caller)','memory.data(&mut *caller).len()')
        code=code.replace('(wanted_pages - current_pages) as u64','(wanted_pages - current_pages) as u32')
        code=re.sub(r'let i32_global =\s*wasmi::GlobalType::new\(wasmi::core::ValType::I32, wasmi::Mutability::Const\);','',code)
        code=re.sub(r'wasmi::Global::new\(&mut store, i32_global(?:\.clone\(\))?, (\w+)\.into\(\)\)\?',r'wasmi::Global::new(&mut store, \1.into(), wasmi::Mutability::Const)',code)
        code=code.replace('let Some(Ref::Func(Some(func))) = table.get(&mut *caller, idx as u64) else {\n        return Ok(0);\n    };','let Some(Val::FuncRef(reference)) = table.get(&mut *caller, idx) else { return Ok(0); };\n    let Some(func) = reference.func() else { return Ok(0); };')
        code=code.replace('let Some(Ref::Func(Some(func))) = table.get(&mut *caller, idx as u64) else {\n        return Ok(());\n    };','let Some(Val::FuncRef(reference)) = table.get(&mut *caller, idx) else { return Ok(()); };\n    let Some(func) = reference.func() else { return Ok(()); };')
        if name=='sdk.rs':
            def host_return(match):
                result,body=match.group(1),match.group(2)
                return '-> std::result::Result<'+result+', wasmi::Error> { (|| -> Result<'+result+'> {'+body+'\n            })().map_err(|error|wasmi::Error::new(error.to_string()))\n            },\n        )?;'
            code,count=re.subn(r'-> Result<(i32|\(\))> \{(.*?)\n            \},\n        \)\?;',host_return,code,flags=re.S)
            if count!=2:raise ValueError('Unexpected SDK host function shape')
        path.write_text(code,encoding='utf8')
