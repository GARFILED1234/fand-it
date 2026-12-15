# 北洋园校园失物招领地图

使用 Node.js 22.12+（推荐 24）。在包含 package.json 的目录执行以下命令。

    npm ci
    npm run dev -- --open /map

打开 http://127.0.0.1:5173/map 。若当前已有 FandIt 运行，直接打开该地址。需要换端口时可以执行 npm run dev -- --port 5175 --open /map。
生产构建使用 npm run build，预览使用 npm run preview -- --open /map。部署时需将前端路由回退至 index.html。

## 页面与数据

底图仅绘制陆地、固定水系、路网与路名、校门。中心水系、环校河、明德北道不参与交互。两处页面的建筑均由 SVG 轮廓绘制。数据来源可在地图顶部切换。

- 从导航进入 /map?source=board，读取 Spring Boot 的 /api/items。仅定位可识别的【建筑名】或唯一对应图书馆、第一食堂、综合体育馆的区域。校门和未指定楼号的教学楼等帖子仍可在广场查找。选中列表记录后可打开详情。重新进入该模式时刷新数据。
- 单独启动前端可进入 /map。此模式的示例和弹窗发布仅在当前页面有效。选定建筑后点击「在此发布到广场」进入正式表单，需要后端。
- 项目整体验收使用仓库根目录的启动脚本与 npm run e2e（需要打包后的后端及本机 Edge）。

- src/views/CampusMapPage.vue 管理地图、筛选条件、预览、发布和列表联动。
- src/components/CampusMap.vue 使用 public/campus-base.svg 作为底图，沿用原图 public/campus-map.jpg 的 1880 × 1318 像素坐标。点击透明热点，实际响应范围不会随放大抖动。鼠标左键按住拖动，滚轮围绕指针缩放，左上角按钮调整比例或复位。
- src/components/RegionZoomPreview.vue 根据路径包围盒生成正方形局部视窗。
- src/components/LostFoundList.vue 按时间倒序展示，点选记录查看示例联系方式并定位。
- src/components/PublishModal.vue 支持失物、招领两种方向。使用虚构联系方式。
- src/data/campusContours.json 保存 108 个区域的多环轮廓。src/data/campusBlocks.js 负责命名、统计、原始帖子与楼号映射。新增空区域可以直接发布。轮廓从高清 PNG 的色块提取，按 JPG 坐标对齐。文字遮挡、相连建筑拆分及压缩会产生局部偏差。
- src/data/lostItems.js 构造 95 条初始记录。lostCount 表示寻找中，foundCount 表示已归还。角标是该区域全部记录数，筛选只改变高亮和列表。
- 精细区域 regionId 与原发布页六类 locationId 独立。没有修改后端接口或数据库。地图图源为用户提供的天津大学北洋园校区导览图，原图标注天津大学、天外天。

## 素材维护

public/lost-photos.png 为 AI 生成的物品示例图集，ExamplePhoto.vue 按名称和示例标识显示。新发布内容不会冒用示例图。工具 tools/trace-map.py 仅用于从指定的原始 PNG 再提取路径，普通运行不需要 Python。若重新生成，在 frontend 下使用 Python 3.12、Pillow、NumPy 和 opencv-python-headless 5.1.0.95。不同原图或工具版本可能导致连通分量编号变化，替换文件前应逐区核对。



## 原图配准与复查

在 frontend 目录执行 python tools/trace-map.py。程序核对 src/assets/beiyangyuan.png 的 SHA-256 后，从原图左上角 (1060, 748) 起读取 7520 × 5272 像素。两个页面均以 1880 × 1318 为统一视口，每个 SVG 单位对应原图 4 像素。仅悬浮动画临时放大区域，移开后恢复。

- tools/geometry-check.json 每行记录图层 ID、提取后像素数、矢量边界回填与提取掩码的差异像素数。该检查包含修补后的区域。
- tools/source-check.json 按从上到下、从左到右记录九种偏移的同色像素重合数，横纵偏移分别取 -1、0、1 个原图像素。第 5 项是当前坐标。它衡量局部配准，不能验证每一处缺失的轮廓。
- 校内陆地填平建筑底部，路名和校门文字独立排版，部分道路被字标遮挡的位置按邻接边界补齐。左下津港快速路沿用原图像素。西北缩略图、东北指北针及右侧图框遮挡的路段按可见路缘延伸，属于示意补绘。tools/geometry.py 中的 repair_outer_roads 检查六条跨越断点的采样线。
