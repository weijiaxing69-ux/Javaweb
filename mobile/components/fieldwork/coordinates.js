// Native maps in mainland China use GCJ-02. Persisted business geometry is WGS84.
const pi=Math.PI,a=6378245,ee=.006693421622965943
const outside=(x,y)=>x<72.004||x>137.8347||y<.8293||y>55.8271
function offset(x,y){let lat=-100+2*x+3*y+.2*y*y+.1*x*y+.2*Math.sqrt(Math.abs(x));let lng=300+x+2*y+.1*x*x+.1*x*y+.1*Math.sqrt(Math.abs(x));lat+=(20*Math.sin(6*x*pi)+20*Math.sin(2*x*pi))*2/3;lat+=(20*Math.sin(y*pi)+40*Math.sin(y/3*pi))*2/3;lat+=(160*Math.sin(y/12*pi)+320*Math.sin(y*pi/30))*2/3;lng+=(20*Math.sin(6*x*pi)+20*Math.sin(2*x*pi))*2/3;lng+=(20*Math.sin(x*pi)+40*Math.sin(x/3*pi))*2/3;lng+=(150*Math.sin(x/12*pi)+300*Math.sin(x/30*pi))*2/3;return [lng,lat]}
export function toMap([x,y]){if(outside(x,y))return [x,y];let [dx,dy]=offset(x-105,y-35);const rad=y/180*pi,magic=1-ee*Math.sin(rad)**2,sqrt=Math.sqrt(magic);dy=dy*180/((a*(1-ee))/(magic*sqrt)*pi);dx=dx*180/(a/sqrt*Math.cos(rad)*pi);return [x+dx,y+dy]}
export function toWgs(point){if(outside(...point))return point;let guess=[...point];for(let i=0;i<5;i++){const mapped=toMap(guess);guess=[guess[0]+point[0]-mapped[0],guess[1]+point[1]-mapped[1]]}return guess.map(x=>+x.toFixed(7))}
