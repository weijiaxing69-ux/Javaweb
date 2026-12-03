export function fieldChoices(field,options,form,labels){
  let values=field.items?field.items.map(id=>({id,name:labels[id]||id})):(options[field.source]||[])
  if(field.source==='work-areas'&&form.organizationId)values=values.filter(row=>row.organizationId===form.organizationId)
  if(field.source==='subareas'&&form.workAreaId)values=values.filter(row=>row.workAreaId===form.workAreaId)
  values=values.map(row=>({...row,name:row.name||row.displayName||row.username||String(row.id)}))
  if(field.type==='select')values=[{id:null,name:field.required?'请选择':field.key==='subareaId'?'整个作业区（不指定分区）':'留空'},...values]
  return values
}
export function selectField(form,field,selected){
  const previous=form[field.key];form[field.key]=selected?.id??null;if(previous===form[field.key])return
  if(field.key==='organizationId'){form.managerId=null;form.workAreaIds=[]}
  if(field.key==='projectId'){form.workAreaId=null;form.subareaId=null}
  if(field.key==='workAreaId'){form.subareaId=null;if(selected){form.centerLongitude=selected.centerLongitude;form.centerLatitude=selected.centerLatitude}}
}
