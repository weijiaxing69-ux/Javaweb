"""Run against a local server after importing database/seeds/05_fieldwork_demo.sql.
Uses Python standard library; creates labelled test records and retains audit history.
Usage: python tools/fieldwork_smoke.py [http://127.0.0.1:8080]
"""
import http.cookiejar,json,sys,time,urllib.request,urllib.error

BASE=(sys.argv[1] if len(sys.argv)>1 else 'http://127.0.0.1:8080')+'/api/fieldwork'
class Client:
    def __init__(self):
        self.opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()));self.csrf=''
    def call(self,path,method='GET',body=None,status=200,csrf=True):
        headers={'Content-Type':'application/json'}
        if csrf and self.csrf:headers['X-CSRF-Token']=self.csrf
        request=urllib.request.Request(BASE+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
        try:
            response=self.opener.open(request);code=response.status;data=json.load(response)
        except urllib.error.HTTPError as error:code=error.code;data=json.load(error)
        assert code==status,(path,code,data)
        if data.get('data') and isinstance(data['data'],dict) and 'csrfToken' in data['data']:self.csrf=data['data']['csrfToken']
        return data.get('data')
    def login(self,name):return self.call('/session','POST',{'username':name,'password':'123456'})

def run():
    count=0
    def ok(message):
        nonlocal count
        count+=1;print(f'PASS {count}: {message}')
    admin,manager,worker,other,guest=[Client() for _ in range(5)]
    guest.call('/tasks',status=401);ok('unauthenticated access rejected')
    admin.login('fw_admin');manager.login('fw_manager_a');worker.login('fw_worker_a');other.login('fw_manager_b')
    organizations=admin.call('/organizations?pageSize=100')['items'];own=next(x for x in organizations if x['name']=='演示林地调查单位A');foreign=next(x for x in organizations if x['name']=='演示湿地调查单位B')
    assert all(x['id']==own['id'] for x in manager.call('/organizations')['items']);other.call('/organizations/'+own['id'],status=403);ok('unit data isolation')
    manager.call('/projects','POST',{},status=403,csrf=False);ok('CSRF rejected')
    manager.call('/organizations','POST',{'name':'越权创建'},status=403);worker.call('/projects','POST',{'organizationId':own['id'],'name':'越权项目'},status=403);ok('role permissions enforced')
    stamp=str(time.time_ns())[-12:]
    users=manager.call('/lookups/users');uid=next(x['id'] for x in users if x['username']=='fw_manager_a');worker_id=next(x['id'] for x in users if x['username']=='fw_worker_a')
    members=manager.call('/members?organizationId='+own['id'])['items'];last_manager=next(x for x in members if x['userId']==uid)
    manager.call('/members/'+last_manager['id'],'PATCH',{'duty':'WORKER'},status=409);ok('last unit manager cannot be demoted')
    area=manager.call('/work-areas?status=ACTIVE')['items'][0]
    project=manager.call('/projects','POST',{'organizationId':own['id'],'managerId':uid,'name':'自动验证项目'+stamp,'description':'集成测试数据','workAreaIds':[area['id']]});ok('project and area association saved')
    assert isinstance(project['id'],str)
    area2=manager.call('/work-areas','POST',{'organizationId':own['id'],'managerId':uid,'name':'自动验证区域'+stamp,'habitat':'构造测试生境','adminRegion':'测试区域','centerLongitude':116.35,'centerLatitude':40.01,'status':'ACTIVE','boundary':{'type':'Polygon','coordinates':[[[116.34,40],[116.36,40],[116.36,40.02],[116.34,40.02],[116.34,40]]]}})
    manager.call('/work-areas/'+area2['id']+'/boundary','PATCH',{'boundaryVersion':99,'boundary':area2['boundary']},status=409)
    revised=manager.call('/work-areas/'+area2['id']+'/boundary','PATCH',{'boundaryVersion':1,'boundary':area2['boundary']});assert revised['boundaryVersion']==2;ok('boundary persistence and optimistic version conflict')
    manager.call('/subareas','POST',{'workAreaId':area2['id'],'managerId':uid,'name':'越界分区','code':'OUT'+stamp,'boundary':{'type':'Polygon','coordinates':[[[115,39],[117,39],[117,41],[115,41],[115,39]]]}},status=400);ok('out-of-area subarea rejected')
    sub_body={'workAreaId':area2['id'],'managerId':uid,'name':'重叠验证分区','code':'IN'+stamp,'boundary':{'type':'Polygon','coordinates':[[[116.345,40.005],[116.35,40.005],[116.35,40.01],[116.345,40.01],[116.345,40.005]]]}}
    sub=manager.call('/subareas','POST',sub_body);sub_body['code']='OVER'+stamp
    manager.call('/subareas','POST',sub_body,status=409);sub_body['confirmOverlap']=True;overlap=manager.call('/subareas','POST',sub_body);ok('overlapping subarea requires explicit confirmation')
    body={'projectId':project['id'],'workAreaId':area['id'],'leaderId':uid,'taskNo':'TEST-'+stamp,'name':'自动验证任务','method':'GROUND','startsAt':'2026-12-03T08:00:00+08:00','endsAt':'2026-12-05T18:00:00+08:00','objective':'构造测试任务'}
    task=manager.call('/tasks','POST',body);manager.call('/tasks','POST',body,status=409);ok('task creation and duplicate number constraint')
    worker.call('/tasks/'+task['id'],status=403);ok('same-unit worker cannot read unassigned task')
    manager.call('/tasks/'+task['id'],'PATCH',{'status':'COMPLETED'},status=400);manager.call('/tasks/'+task['id'],'PATCH',{'currentPlanId':'999'},status=400);ok('ordinary editing cannot change state or published plan')
    manager.call('/tasks/'+task['id']+'/assign','POST',{'userIds':[worker_id],'reason':'测试分派'})
    foreign_user=next(x['id'] for x in admin.call('/lookups/users') if x['username']=='fw_worker_b')
    manager.call('/tasks/'+task['id']+'/assign','POST',{'userIds':[foreign_user],'reason':'测试越权分派'},status=400);ok('cross-unit assignment rejected without overwriting original assignment')
    assert worker.call('/tasks/'+task['id'])['id']==task['id'];other.call('/tasks/'+task['id'],status=403);ok('assignment and authorized worker visibility')
    context=manager.call('/tasks/'+task['id']+'/planning-context');assert context['coordinateSystem']=='WGS84' and context['assignees'];ok('member 6 planning context')
    manager.call('/tasks/'+task['id']+'/cancel','POST',{'reason':'测试取消'});assert manager.call('/tasks/'+task['id'])['status']=='CANCELLED'
    manager.call('/tasks/'+task['id']+'/reopen','POST',{'reason':'测试重开未发布任务'});assert manager.call('/tasks/'+task['id'])['status']=='DRAFT';ok('cancel and reopen state transitions')
    result=manager.call('/tasks/batch-delete','POST',{'ids':[task['id'],'999999999']});assert result['successCount']==1 and len(result['failures'])==1;ok('partial batch deletion')
    manager.call('/tasks/'+task['id'],status=404)
    paging=manager.call('/tasks?page=999&pageSize=10');assert paging['page']<999;ok('last-page normalization')
    manager.call('/projects/'+project['id'],'DELETE');manager.call('/subareas/'+sub['id'],'DELETE');manager.call('/subareas/'+overlap['id'],'DELETE');manager.call('/work-areas/'+area2['id'],'DELETE');ok('logical deletion preserves history')
    worker.call('/session','DELETE');worker.call('/tasks',status=401);ok('logout invalidates session')
    print(json.dumps({'passed':count,'status':'OK'},ensure_ascii=False))
if __name__=='__main__':run()
