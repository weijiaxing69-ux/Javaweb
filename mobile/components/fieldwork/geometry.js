export const clone=value=>value==null?null:JSON.parse(JSON.stringify(value))
export function coordinate(point){if(!Array.isArray(point)||point.length!==2||!point.every(Number.isFinite)||point[0]<-180||point[0]>180||point[1]<-90||point[1]>90)throw new Error('经纬度超出范围');return point}
export function polygon(points){if(points.length<3)throw new Error('至少选择三个顶点');points.forEach(coordinate);return {type:'Polygon',coordinates:[[...points.map(p=>[...p]),[...points[0]]]]}}
export function rectangle(a,b){coordinate(a);coordinate(b);if(a[0]===b[0]||a[1]===b[1])throw new Error('矩形必须有有效面积');return polygon([a,[b[0],a[1]],b,[a[0],b[1]]])}
export function ring(boundary){
  if(boundary?.type==='Polygon')return boundary.coordinates[0]
  if(boundary?.type==='Point'){const [x,y]=boundary.coordinates,r=Number(boundary.radiusMeters);return Array.from({length:65},(_,i)=>{const angle=i*Math.PI/32;return [x+r*Math.cos(angle)/(111320*Math.cos(y*Math.PI/180)),y+r*Math.sin(angle)/111320]})}
  return []
}
export function parseGeometry(text){const value=JSON.parse(text);if(value.type==='Polygon'){const points=value.coordinates?.[0];if(!points||points.length<4)throw new Error('多边形至少需要三个顶点且首尾闭合');points.forEach(coordinate);if(JSON.stringify(points[0])!==JSON.stringify(points.at(-1)))throw new Error('多边形必须闭合')}
else if(value.type==='Point'){coordinate(value.coordinates);if(!(Number(value.radiusMeters)>0))throw new Error('圆形半径须大于0')}else throw new Error('仅支持Polygon或带radiusMeters的Point');return value}
