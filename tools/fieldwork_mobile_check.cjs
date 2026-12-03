const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict')
const {parse,compileScript,compileTemplate}=require('../mobile/node_modules/@vue/compiler-sfc')
const root=path.resolve('mobile'),pages=JSON.parse(fs.readFileSync(path.join(root,'pages.json'),'utf8'))
const selected=pages.pages.filter(p=>p.path.startsWith('pages/modules/fieldwork/'))
assert.equal(selected.length,23)
function walk(dir){return fs.readdirSync(dir,{withFileTypes:true}).flatMap(e=>e.isDirectory()?walk(path.join(dir,e.name)):e.name.endsWith('.vue')?[path.join(dir,e.name)]:[])}
const files=[...walk(path.join(root,'pages')),...walk(path.join(root,'components')),path.join(root,'App.vue')]
for(const file of files){
 const {descriptor,errors}=parse(fs.readFileSync(file,'utf8'),{filename:file});assert.equal(errors.length,0,file)
 const script=compileScript(descriptor,{id:file});const template=descriptor.template?compileTemplate({source:descriptor.template.content,filename:file,id:file,compilerOptions:{bindingMetadata:script.bindings}}):{errors:[]}
 assert.equal(template.errors.length,0,file+JSON.stringify(template.errors))
 for(const match of script.content.matchAll(/from ['"]([^'"]+)['"]/g)){if(match[1].startsWith('.'))assert.ok(fs.existsSync(path.resolve(path.dirname(file),match[1])),file+' missing '+match[1])}
}
;(async()=>{const {toMap,toWgs}=await import('../mobile/components/fieldwork/coordinates.js');for(const p of [[116.35,40.01],[121.47,31.23],[-73.9,40.7]]){const result=toWgs(toMap(p));assert.ok(Math.abs(result[0]-p[0])<.000001&&Math.abs(result[1]-p[1])<.000001)}console.log('PASS: 23 registered fieldwork pages, '+files.length+' Vue files compiled, relative imports resolved, coordinate conversions verified. Native GPS requires device verification.')})().catch(e=>{console.error(e);process.exit(1)})
