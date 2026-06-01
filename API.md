# OFD Converter Service API

当前版本在原有单文件转换基础上，新增了页码范围、批量转换、多图生成多页 OFD、OFD 信息增强和 Swagger UI。

## 访问入口

- Web 工作台：`http://<host>:5006/`
- Swagger UI：`http://<host>:5006/swagger-ui.html`
- OpenAPI JSON：`http://<host>:5006/v3/api-docs`
- 健康检查：`GET /api/v1/health`
- 能力覆盖：`GET /api/v1/capabilities`

## 页码范围 pageRange

所有支持页码的接口均使用用户可读的 1 起始页码：

```text
all       全部页面
1         第 1 页
1-3       第 1 到第 3 页
1,3,5     第 1、3、5 页
3,1,2     按 3、1、2 的顺序导出/转换
1,2,2     支持重复页面
```

## 单文件转换

| 接口 | 方法 | 参数 | 返回 |
|---|---|---|---|
| `/api/v1/convert/ofd-to-pdf` | POST | `file`, `pageRange` | PDF |
| `/api/v1/convert/pdf-to-ofd` | POST | `file`, `pageRange`, `copyAttachments`, `copyBookmarks`, `uupmm` | OFD |
| `/api/v1/convert/ofd-to-images` | POST | `file`, `type=png/jpg/bmp`, `ppm`, `pageRange` | ZIP |
| `/api/v1/convert/pdf-to-images` | POST | `file`, `type=png/jpg`, `dpi`, `pageRange` | ZIP |
| `/api/v1/convert/ofd-to-html` | POST | `file`, `mode=standard/image`, `pageRange` | HTML |
| `/api/v1/convert/ofd-to-svg` | POST | `file`, `ppm`, `pageRange` | ZIP |
| `/api/v1/convert/ofd-to-text` | POST | `file`, `pageRange` | TXT |
| `/api/v1/convert/image-to-ofd` | POST | `file`, `ppm` | OFD |
| `/api/v1/convert/images-to-ofd` | POST | `files[]`, `ppm` | OFD |
| `/api/v1/convert/text-to-ofd` | POST | `file`, `fontSize` | OFD |
| `/api/v1/ofd/info` | POST | `file` | JSON |

## 批量转换

| 接口 | 方法 | 参数 | 返回 |
|---|---|---|---|
| `/api/v1/batch/ofd-to-pdf` | POST | `files[]`, `pageRange` | ZIP |
| `/api/v1/batch/ofd-to-images` | POST | `files[]`, `type`, `ppm`, `pageRange` | ZIP |
| `/api/v1/batch/pdf-to-images` | POST | `files[]`, `type`, `dpi`, `pageRange` | ZIP |

## curl 示例

```bash
curl -F "file=@demo.ofd" -F "pageRange=1-3" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-pdf \
  -o demo.pdf

curl -F "files=@a.ofd" -F "files=@b.ofd" \
  http://127.0.0.1:5006/api/v1/batch/ofd-to-pdf \
  -o batch-ofd-to-pdf.zip

curl -F "file=@demo.ofd" \
  http://127.0.0.1:5006/api/v1/ofd/info
```

## 已纳入设计但未直接实现的高级能力

这些能力属于 OFDRW 的 tool/sign/crypto/reader 深度模块或外部 OCR 集成，已在 UI 的“高级能力规划”和 `/api/v1/capabilities` 中列出，建议后续分阶段接入：

- OFD 合并、拆分、裁剪、页面重组
- 签章详情、验签、签名清理
- 文档保护、加密、完整性校验
- 图片型 OFD 自动 OCR 兜底
- 异步任务、历史记录、结果保留
