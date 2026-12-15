-- Fictional identities and objects. No active passwords.
INSERT INTO app_user(id,nickname) VALUES (1,'小林'),(2,'小周'),(3,'小陈');
INSERT INTO category VALUES (1,'数码产品'),(2,'生活用品'),(3,'书籍文具'),(4,'衣物配饰'),(5,'其他');
INSERT INTO location VALUES (1,'图书馆'),(2,'第一食堂'),(3,'教学楼'),(4,'体育馆'),(5,'宿舍区'),(6,'其他');
INSERT INTO item(owner_id,kind,title,category_id,location_id,color,description,event_date) VALUES
(1,'LOST','白色无线耳机',1,1,'白色','自习结束后发现耳机不见了，耳机装在充电盒里。','2026-12-10'),
(2,'FOUND','白色耳机盒',1,1,'白色','在三楼靠窗座位旁捡到，请说明保护套的图案。','2026-12-10'),
(3,'FOUND','蓝色折叠伞',2,2,'蓝色','在食堂一楼入口处拾到，已晾干。','2026-12-11'),
(1,'LOST','深绿帆布包',4,3,'绿色','可能落在阶梯教室，包里装有笔记本。','2026-12-11'),
(2,'LOST','高等数学笔记',3,4,'黑色','黑色硬壳笔记本，里面有手写公式。','2026-12-12'),
(3,'FOUND','银色保温杯',2,3,'银色','在二楼走廊的长椅上捡到。','2026-12-12');
