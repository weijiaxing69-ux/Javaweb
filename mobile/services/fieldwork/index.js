import {request} from '../http.js'
export function fieldwork(path,method='GET',data){return request(path.startsWith('/api/')?path:'/api/fieldwork'+path,{method,data})}
