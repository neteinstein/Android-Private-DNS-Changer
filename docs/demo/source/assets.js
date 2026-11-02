const {chromium}=require('playwright');
(async()=>{const b=await chromium.launch();const p=await b.newPage({viewport:{width:1000,height:800}});
await p.goto('file://'+__dirname+'/assets.html');
await (await p.$('#icon')).screenshot({path:process.argv[2]+'/icon.png'});
await (await p.$('#feat')).screenshot({path:process.argv[2]+'/feat.png'});await b.close()})();
