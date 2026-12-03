import fs from 'node:fs'
import path from 'node:path'
import { pathToFileURL, fileURLToPath } from 'node:url'
const root = path.dirname(fileURLToPath(import.meta.url))
const output = path.join(root, '最终版')
const model = JSON.parse(fs.readFileSync(path.join(output, 'final-er-model.json'), 'utf8'))
const { instance } = await import(pathToFileURL(process.env.ER_VIZ_MODULE))
const viz = await instance()
const quote = value => JSON.stringify(String(value))
const all = []
for (let i=0; i<model.pages.length; i++) {
  const page = model.pages[i]
  const byName = new Map(page.entities.map((e,j)=>[e.name,{...e, id:`E${j}`}]))
  const lines = ['digraph ER {',
    'graph [rankdir=LR, splines=polyline, nodesep=0.28, ranksep=0.55, margin=0.15, pad=0.2, outputorder=edgesfirst];',
    'node [fontname="Microsoft YaHei", fontsize=12, fixedsize=true, margin=0, color=black];',
    'edge [fontname="Microsoft YaHei", fontsize=11, arrowhead=none, color=black];']
  for (const e of byName.values()) {
    // Main entities reserve a rectangular attribute envelope. Reference entities stay compact.
    const detailed = e.attrs.length > 0
    lines.push(`${e.id} [label=${quote(e.name)},shape=box,width=${detailed?4.65:1.85},height=${detailed?2.8:0.55}];`)
  }
  for (const r of page.relations) {
    lines.push(`${r.id} [label=${quote(r.name)},shape=diamond,width=1.35,height=0.78];`)
    const a=byName.get(r.a), b=byName.get(r.b)
    const optional = r.a===r.b
    lines.push(`${a.id}:e -> ${r.id}:w [label=${quote(r.ca)},minlen=1];`)
    lines.push(`${r.id}:e -> ${b.id}:w [label=${quote(r.cb)},minlen=1${optional?',constraint=false':''}];`)
  }
  lines.push('}')
  const dot=lines.join('\n')
  fs.writeFileSync(path.join(output,`${page.name}.dot`),dot)
  const rendered=viz.renderJSON(dot)
  const nodes=new Map(rendered.objects.filter(o=>o.pos).map(o=>[o.name,o]))
  const bb=rendered.bb.split(',').map(Number)
  const result={name:page.name,width:bb[2]/72+1.0,height:bb[3]/72+3.0,notes:page.notes,entities:[],relations:[],edges:[]}
  const position = str=>str.split(',').map(v=>Number(v)/72)
  for (const e of byName.values()) {
    const n=nodes.get(e.id),[x,y]=position(n.pos)
    result.entities.push({...e,x:x+0.5,y:y+1.4})
  }
  for (const r of page.relations) {
    const n=nodes.get(r.id),[x,y]=position(n.pos)
    result.relations.push({...r,x:x+0.5,y:y+1.4})
  }
  for (const edge of rendered.edges) {
    const tail=rendered.objects.find(o=>o._gvid===edge.tail)
    const head=rendered.objects.find(o=>o._gvid===edge.head)
    const draw=edge._draw_.find(op=>op.op==='b'||op.op==='L')
    if (!draw) throw new Error('No edge geometry')
    const points=draw.points.map(([x,y])=>[x/72+0.5,y/72+1.4])
    // Join the actual entity rectangle, not the invisible attribute envelope.
    if(tail.name.startsWith('E')) {
      const [x,y]=position(tail.pos)
      points.unshift([x+0.5+0.94,y+1.4])
    }
    if(head.name.startsWith('E')) {
      const [x,y]=position(head.pos)
      points.push([x+0.5-0.94,y+1.4])
    }
    const labelPosition=position(edge.lp)
    result.edges.push({points,label:edge.label,lx:labelPosition[0]+0.5,ly:labelPosition[1]+1.4})
  }
  all.push(result)
  console.log(`LAYOUT ${page.name}: ${result.width.toFixed(1)} x ${result.height.toFixed(1)} in`)
}
fs.writeFileSync(path.join(output,'final-layout.json'),JSON.stringify(all,null,2))
