import {reactive} from 'vue'
import {request,clearCredentials} from './http.js'
export const account=reactive({user:null})
export async function currentUser(){try{const user=await request('/api/identity/auth/me');const scope=await request('/api/fieldwork/session');account.user={...user,...scope};return account.user}catch(error){if(error.status===401)account.user=null;throw error}}
export async function login(username,password){await request('/api/identity/auth/login',{method:'POST',data:{username,password}});return currentUser()}
export async function logout(){await request('/api/identity/auth/logout',{method:'POST'});clearCredentials();account.user=null}
export function clearLocalSession(){clearCredentials();account.user=null}
