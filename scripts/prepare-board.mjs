import fs from 'node:fs'
const root='target/board-preview/', java='backend/src/main/java/cn/fandit/'
function patch(path,from,to){
  const file=root+path, raw=fs.readFileSync(file,'utf8')
  if(!raw.includes(from)) throw Error(path+' missing '+from)
  fs.writeFileSync(file,raw.replaceAll(from,to))
}
patch('database/seed.sql','第一食堂','食堂')
patch('database/schema.sql',"'APPROVED','RETURNED'","'APPROVED','RETURNED','HIDDEN'")
fs.mkdirSync(root+java+'admin',{recursive:true})
fs.copyFileSync('scripts/BoardAdmin.java',root+java+'admin/BoardAdmin.java')
for(const f of ['message/Inbox.java','item/MatchAlerts.java'])
  fs.writeFileSync(root+java+f,fs.readFileSync(java+f,'utf8').replaceAll('DemoIdentity','CurrentUser'))
patch(java+'item/ItemMapper.java','WHERE id=#{id}"', 'WHERE id=#{id} AND status!=\'HIDDEN\'"')
patch(java+'item/ItemMapper.java','WHERE (#{kind}',"WHERE status!='HIDDEN' AND (#{kind}")
patch(java+'file/ImageService.java','SELECT storage_key FROM item_image WHERE item_id=?',"SELECT storage_key FROM item_image WHERE item_id=? AND EXISTS (SELECT 1 FROM item WHERE item.id=item_image.item_id AND item.status!='HIDDEN')")
patch(java+'item/ItemService.java','class ItemService {','class ItemService {\n    @org.springframework.beans.factory.annotation.Autowired private MatchAlerts alerts;')
patch(java+'item/ItemService.java','audit.write(actor.id(), "ITEM_CREATE", id);','audit.write(actor.id(), "ITEM_CREATE", id);\n        alerts.notifyOwners(get(id));')
