# 本次改造说明

## 后端增强

1. 增加 Swagger/OpenAPI：`/swagger-ui.html`、`/v3/api-docs`。
2. 单文件转换接口增加 `pageRange`：OFD→PDF、PDF→OFD、OFD→图片、PDF→图片、OFD→HTML、OFD→SVG、OFD→TXT。
3. PDF→OFD 增加 `copyAttachments`、`copyBookmarks`、`uupmm` 参数。
4. OFD→图片增加 BMP 格式。
5. OFD→HTML 增加 `standard` 和 `image` 两种模式。
6. 新增多图生成多页 OFD：`/api/v1/convert/images-to-ofd`。
7. 新增批量转换接口：批量 OFD→PDF、批量 OFD→图片、批量 PDF→图片。
8. OFD 信息读取增加 SHA-256 和文本可提取性检测。
9. 中文文件名不再被替换为下划线。
10. 转换失败时清理临时目录，减少垃圾文件残留。
11. 增加 CORS 配置：`ALLOWED_ORIGINS`。

## 前端改造

1. 改造成三栏企业级工作台：功能导航、转换工作区、任务反馈/历史/能力矩阵。
2. 覆盖所有已实现接口，并为高级能力保留规划入口。
3. 支持单文件、多文件、JSON 信息读取、自动下载、最近任务记录。
4. 内置 Swagger 入口和 OpenAPI JSON 入口。

## 注意

当前运行环境内没有 `mvn` 命令，未能在本环境完成 Maven 编译校验。部署服务器有 Maven 或通过 Docker 构建时可直接执行：

```bash
mvn clean package -DskipTests
```
