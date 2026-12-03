"""Regression checks for desktop completion; uses labelled fixtures and preserves history.
The MySQL login-path is used only to create published-plan fixtures and hold test locks.
"""
import concurrent.futures,http.cookiejar,json,pathlib,subprocess,sys,time,urllib.request,urllib.error
ORIGIN=sys.argv[1] if len(sys.argv)>1 else 'http://127.0.0.1:18781'
MYSQL=r'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
RESULTS=[]
def check(name,condition=True):
    assert condition,name
    RESULTS.append(name);print('PASS:',name)
def sql(statement):
    return subprocess.check_output([MYSQL,'--login-path=charging-v14','--default-character-set=utf8mb4','--batch','--skip-column-names','--database=senzhi','--execute='+statement],text=True,encoding='utf-8').strip()
def quote(value):return "'"+str(value).replace('\\','\\\\').replace("'","''")+"'"
class Client:
    def __init__(self):self.opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()));self.csrf=''
    def request(self,path,method='GET',body=None):
        request=urllib.request.Request(ORIGIN+'/api'+path,data=None if body is None else json.dumps(body).encode(),method=method,headers={'Content-Type':'application/json','X-CSRF-Token':self.csrf})
        try:r=self.opener.open(request);status=r.status;result=json.load(r)
        except urllib.error.HTTPError as error:status=error.code;result=json.load(error)
        return status,result
    def call(self,path,method='GET',body=None,status=200):
        actual,result=self.request(path,method,body);assert actual==status,(path,actual,result)
        data=result.get('data')
        if isinstance(data,dict) and data.get('csrfToken'):self.csrf=data['csrfToken']
        return data
    def login(self,name):return self.call('/identity/session','POST',{'username':name,'password':'123456'})

def locked_requests(statement,actions):
    process=subprocess.Popen([MYSQL,'--login-path=charging-v14','--unbuffered','--batch','--skip-column-names','--execute='+statement],stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True)
    try:
        while True:
            line=process.stdout.readline()
            if 'LOCKED' in line:break
            if not line:raise AssertionError('Could not acquire test lock')
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:results=list(pool.map(lambda action:action(),actions))
        assert process.wait(timeout=10)==0
        return results
    finally:
        if process.poll() is None:process.wait(timeout=10)

def run():
    manager,worker,foreign,admin=[Client() for _ in range(4)]
    me=manager.login('fw_manager_a');worker.login('fw_worker_a');foreign.login('fw_manager_b');admin.login('fw_admin')
    check('unified login is recognized by Fieldwork',manager.call('/fieldwork/session')['id']==me['id'] and manager.call('/identity/me')['id']==me['id'])
    org=manager.call('/fieldwork/organizations')['items'][0]['id'];uid=me['id'];wid=worker.call('/identity/me')['id'];stamp=str(time.time_ns())[-12:]
    base_area=manager.call('/fieldwork/work-areas?status=ACTIVE')['items'][0]
    count_before=base_area['taskCount'];project=None;task=None;area=None;created_subareas=[]
    try:
        project=manager.call('/fieldwork/projects','POST',{'organizationId':org,'managerId':uid,'name':'补齐回归项目'+stamp,'workAreaIds':[base_area['id']]})
        task=manager.call('/fieldwork/tasks','POST',{'projectId':project['id'],'workAreaId':base_area['id'],'leaderId':uid,'taskNo':'COMP-'+stamp,'name':'补齐回归任务'+stamp,'method':'GROUND','startsAt':'2026-12-04T08:00:00+08:00','endsAt':'2026-12-10T18:00:00+08:00','objective':'构造回归测试数据'})
        check('area task counts and filtered task list agree',manager.call('/fieldwork/work-areas/'+base_area['id'])['taskCount']==count_before+1 and any(x['id']==task['id'] for x in manager.call('/fieldwork/tasks?workAreaId='+base_area['id']+'&pageSize=100')['items']))
        manager.call('/fieldwork/tasks/'+task['id']+'/assign','POST',{'userIds':[wid],'reason':'公共通知联调'})
        notification=next(x for x in worker.call('/identity/notifications?unread=true&pageSize=100')['items'] if x['targetId']==task['id'])
        foreign.call('/identity/notifications/'+notification['id']+'/read','POST',{},status=404)
        worker.call('/identity/notifications/'+notification['id']+'/read','POST',{})
        check('shared notification delivery, ownership and read status',all(x['id']!=notification['id'] for x in worker.call('/identity/notifications?unread=true&pageSize=100')['items']))
        manager.call('/identity/operation-logs',status=403)
        logs=admin.call('/identity/operation-logs?pageSize=100')['items'];check('shared audit logs and admin-only query',any(x['action']=='ASSIGN' and x['targetId']==task['id'] for x in logs))
        boundary={'type':'Polygon','coordinates':[[[116.34,40],[116.36,40],[116.36,40.02],[116.34,40.02],[116.34,40]]]}
        area=manager.call('/fieldwork/work-areas','POST',{'organizationId':org,'managerId':uid,'name':'并发回归区域'+stamp,'habitat':'测试','adminRegion':'构造坐标','centerLongitude':116.35,'centerLatitude':40.01,'status':'ACTIVE','boundary':boundary})
        actions=[]
        for index in [1,2]:
            b=json.loads(json.dumps(boundary));b['coordinates'][0][1][0]-=index*.00001
            actions.append(lambda b=b:manager.request('/fieldwork/work-areas/'+area['id']+'/boundary','PATCH',{'boundaryVersion':1,'boundary':b}))
        locking="START TRANSACTION;SELECT id FROM senzhi.work_area WHERE id="+area['id']+" FOR UPDATE;SELECT 'LOCKED';DO SLEEP(2);COMMIT;"
        results=locked_requests(locking,actions)
        check('concurrent boundary writes return one 200 and one 409',sorted(status for status,_ in results)==[200,409] and manager.call('/fieldwork/work-areas/'+area['id'])['boundaryVersion']==2)
        sub={'workAreaId':area['id'],'managerId':uid,'name':'并发分区','boundary':{'type':'Polygon','coordinates':[[[116.345,40.005],[116.35,40.005],[116.35,40.01],[116.345,40.01],[116.345,40.005]]]}}
        actions=[lambda code=code:manager.request('/fieldwork/subareas','POST',{**sub,'code':code+stamp}) for code in ['C1','C2']]
        results=locked_requests(locking,actions)
        created_subareas=[result['data']['id'] for status,result in results if status==200]
        check('concurrent sibling creation cannot bypass overlap confirmation',sorted(status for status,_ in results)==[200,409])
        key=task['id'];snapshot=json.dumps({'schemaVersion':1,'source':'regression fixture','taskId':key});requirements=json.dumps({'minPhotos':1,'purpose':'回归测试'})
        plan=sql("INSERT INTO task_plan(task_id,status,version_no,area_snapshot,requirements,task_snapshot,published_by,published_at) VALUES("+key+",'PUBLISHED',1,"+quote(json.dumps(base_area['boundary']))+","+quote(requirements)+","+quote(snapshot)+","+uid+",NOW(3));SELECT LAST_INSERT_ID();")
        point=json.dumps({'type':'Point','coordinates':[float(base_area['centerLongitude']),float(base_area['centerLatitude'])]})
        sql("INSERT INTO plan_site(plan_id,code,name,site_type,order_no,geometry,must_visit,arrival_radius_m,max_accuracy_m,min_photos,min_audio) VALUES("+plan+",'REG-P1','原计划点','POINT',1,"+quote(point)+",1,50,30,1,0);INSERT INTO field_execution(task_id,plan_id,started_by,started_at,summary) VALUES("+key+","+plan+","+wid+",NOW(3),'原执行记录');UPDATE field_task SET status='COMPLETED',current_plan_id="+plan+" WHERE id="+key)
        digest_sql="SELECT SHA2(CONCAT(CAST(area_snapshot AS CHAR),CAST(requirements AS CHAR),CAST(task_snapshot AS CHAR),status,version_no),256) FROM task_plan WHERE id="+plan
        digest=sql(digest_sql)
        manager.call('/fieldwork/tasks/'+key+'/reopen','POST',{'reason':'重开已发布任务回归测试'})
        context=manager.call('/fieldwork/tasks/'+key+'/planning-context');draft=context['draftPlan']
        check('published task reopens with a new draft version',context['task']['status']=='DRAFT' and draft['versionNo']==2 and draft['id']!=plan)
        check('reopen preserves original plan and execution',sql(digest_sql)==digest and context['task']['currentPlanId']==plan and sql('SELECT COUNT(*) FROM field_execution WHERE task_id='+key+' AND plan_id='+plan)=='1')
        check('new draft has copied independent plan points',sql('SELECT COUNT(*) FROM plan_site WHERE plan_id='+draft['id'])=='1' and sql('SELECT id FROM plan_site WHERE plan_id='+draft['id'])!=sql('SELECT id FROM plan_site WHERE plan_id='+plan))
        sql("UPDATE field_task SET status='COMPLETED' WHERE id="+key)
        manager.call('/fieldwork/tasks/'+key+'/reopen','POST',{'reason':'重复草稿冲突回归测试'},status=409)
        check('failed reopen rolls back task state and creates no duplicate draft',manager.call('/fieldwork/tasks/'+key)['status']=='COMPLETED' and sql("SELECT COUNT(*) FROM task_plan WHERE task_id="+key+" AND status='DRAFT'")=='1')
        manager.call('/identity/session','DELETE');manager.call('/fieldwork/tasks',status=401);check('unified logout invalidates all module access')
        manager.login('fw_manager_a')
    finally:
        if task:manager.call('/fieldwork/tasks/'+task['id'],'DELETE')
        if project:manager.call('/fieldwork/projects/'+project['id'],'DELETE')
        for key in created_subareas:manager.call('/fieldwork/subareas/'+key,'DELETE')
        if area:manager.call('/fieldwork/work-areas/'+area['id'],'DELETE')
    pathlib.Path('runtime/fieldwork-completion-result.json').write_text(json.dumps({'passed':True,'count':len(RESULTS),'checks':RESULTS},ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'passed':len(RESULTS),'status':'OK'}))
if __name__=='__main__':run()
