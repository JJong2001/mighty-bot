const fs=require("fs");
function read(p){return fs.readFileSync(p,"utf8").split(/\r?\n/).filter(x=>x.startsWith("RESULT\t")).map(x=>x.split("\t"));}
function analyze(decisions,archive,mode){
 const rows=read(archive), by=new Map();for(const x of rows){let k=x[1]+"|"+x[3];if(!by.has(k))by.set(k,[]);by.get(k).push(x);}
 const picks=read(decisions);const scores=[];
 for(const p of picks){let key=p[1]+"|"+p[2];let xs=by.get(key);if(!xs)continue;
 let arm=p[6]==="FIRST_TRICK"?"FIRST":p[6]==="CardFriend[card=JK]"?"JOKER":"ACE";
 if(p[5]!==p[7]){console.log("UNMATCHED_OPENING",mode,p[1],p[2],p[5],p[7]);continue}
 let old=xs.filter(x=>x[4]==="JOKER"),sel=xs.filter(x=>x[4]===arm);
 let map=new Map(old.map(x=>[x[2],x]));
 for(const x of sel){let o=map.get(x[2]);scores.push({hand:p[1],bid:+p[2],arm,old:+o[6],chosen:+x[6],oldwin:o[8]==="true",newwin:x[8]==="true",oldback:o[9]==="true",newback:x[9]==="true"});}
 }
 for(const b of [15,16]){const r=scores.filter(x=>x.bid===b);if(!r.length)continue;
 const sum=a=>a.reduce((x,y)=>x+y,0);const diff=r.map(x=>x.chosen-x.old);
 let byhand=new Map();for(let i=0;i<r.length;i++){let key=r[i].hand;if(!byhand.has(key))byhand.set(key,[]);byhand.get(key).push(diff[i]);}
 let means=[...byhand.values()].map(a=>sum(a)/a.length), state=1;const random=()=>{state=(Math.imul(1664525,state)+1013904223)>>>0;return state/4294967296};let boot=[];for(let i=0;i<10000;i++){let s=0;for(let j=0;j<means.length;j++)s+=means[Math.floor(random()*means.length)];boot.push(s/means.length);}boot.sort((a,b)=>a-b);
 console.log(JSON.stringify({mode,bid:b,n:r.length,hands:means.length,changed:r.filter(x=>x.arm!=='JOKER').length,old:sum(r.map(x=>x.old))/r.length,new:sum(r.map(x=>x.chosen))/r.length,delta:sum(diff)/r.length,ci:[boot[250],boot[9750]],wins:[r.filter(x=>x.oldwin).length,r.filter(x=>x.newwin).length],back:[r.filter(x=>x.oldback).length,r.filter(x=>x.newback).length]}));
 }
}
analyze(process.argv[2],process.argv[3],"quick");
analyze(process.argv[4],process.argv[5],"live");
analyze(process.argv[4],process.argv[3],"live-choice-quick-holdout");
