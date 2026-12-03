window.senzhiDesktop.onStatus(({message,failed})=>{document.querySelector('#status').textContent=message;document.querySelector('#status').classList.toggle('failed',failed);document.querySelector('#spinner').hidden=failed;document.querySelector('#actions').hidden=!failed})
document.querySelector('#retry').addEventListener('click',()=>window.senzhiDesktop.retry())
document.querySelector('#settings').addEventListener('click',()=>window.senzhiDesktop.openSettings())
document.querySelector('#logs').addEventListener('click',()=>window.senzhiDesktop.openLogs())
