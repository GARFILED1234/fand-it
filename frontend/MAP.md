# 北洋园校园失物招领地图

使用 Node.js 22.12+（推荐 24）。在包含 package.json 的目录执行以下命令。

    npm ci
    npm run dev -- --open /map

打开 http://127.0.0.1:5173/map 。若当前已有 FandIt 运行，直接打开该地址。需要换端口时可以执行 npm run dev -- --port 5175 --open /map。
生产构建使用 npm run build，预览使用 npm run preview -- --open /map。部署时需将前端路由回退至 index.html。

## 页面与数据

底图仅绘制陆地、固定水系、路网与路名、校门。中心水系、环校河、明德北道不参与交互。两处页面的建筑均由 SVG 轮廓绘制。地图只展示可定位的广场帖子。

- 从导航进入 /map，读取 Spring Boot 的 /api/items。仅定位可识别的【建筑名】或唯一对应图书馆、综合体育馆的区域。校门和未指定楼号的教学楼等帖子仍可在广场查找。点击列表卡片直接打开对应物品详情。重新进入地图时刷新数据。
- 选择建筑后点击「发布到广场」进入正式表单。读取和发布帖子需要启动后端。
- 项目整体验收使用仓库根目录的启动脚本与 npm run e2e（需要打包后的后端及本机 Edge）。

- src/views/CampusMapPage.vue 管理地图、筛选条件、区域概况、发布和列表联动。
- src/components/CampusMap.vue 使用 public/campus-base.svg 作为底图，沿用原图 public/campus-map.jpg 的 1880 × 1318 像素坐标。点击透明热点，实际响应范围不会随放大抖动。鼠标左键按住拖动，滚轮围绕指针缩放，左上角按钮调整比例或复位。
- src/components/RegionSummary.vue 显示悬浮或选中区域的名称、类型和信息数量。
- src/components/LostFoundList.vue 按时间倒序展示，点击整张卡片直达物品详情。
- src/data/campusContours.json 保存 108 个区域的多环轮廓。src/data/campusBlocks.js 负责命名、统计、区域分类。新增空区域可以直接发布。轮廓从高清 PNG 的色块提取，按 JPG 坐标对齐。文字遮挡、相连建筑拆分及压缩会产生局部偏差。
- 角标是该区域全部记录数，筛选只改变高亮和列表。
- 精细区域 regionId 与原发布页六类 locationId 独立。没有修改后端接口或数据库。地图图源为用户提供的天津大学北洋园校区导览图，原图标注天津大学、天外天。

## 素材与构建

public/lost-photos.png 为 AI 生成的物品示例图集，ExamplePhoto.vue 按名称和示例标识显示。新发布内容不会冒用示例图。

底图与建筑轮廓已生成。Vite 使用 tools/contours.mjs 编译 src/data/campusContours.json，构建和运行均无需 Python 或 OpenCV。调整建筑轮廓后运行 npm test 和 npm run build，复查建筑与底图的配准。
