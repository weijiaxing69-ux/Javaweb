const {contextBridge,ipcRenderer}=require('electron')
contextBridge.exposeInMainWorld('senzhiDesktop',{
  version: '1.1.0',
  retry:()=>ipcRenderer.invoke('desktop:retry'),
  openSettings:()=>ipcRenderer.invoke('desktop:settings'),
  openLogs:()=>ipcRenderer.invoke('desktop:logs'),
  onStatus:callback=>{const listener=(_event,message)=>callback(message);ipcRenderer.on('desktop:status',listener);return ()=>ipcRenderer.removeListener('desktop:status',listener)}
})
