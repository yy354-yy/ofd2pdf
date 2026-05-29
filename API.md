# OFD Converter Service API

## 基础信息

- Base URL: `http://<server>:5006`
- 上传方式: `multipart/form-data`
- 文件字段名: `file`
- 下载类接口成功时返回二进制文件，并带 `Content-Disposition: attachment`
- JSON 类接口成功时返回 `application/json`
- 最大上传大小: 默认 `100MB`

## 健康检查

```http
GET /api/v1/health
```

成功响应:

```json
{
  "success": true,
  "service": "ofd-converter-java-service",
  "java": "17.0.18",
  "os": "Linux amd64"
}
```

## 转换接口

### OFD 转 PDF

```http
POST /api/v1/convert/ofd-to-pdf
Content-Type: multipart/form-data
```

参数:

| 名称 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | `.ofd` 文件 |

成功返回: `application/pdf`

示例:

```bash
curl --noproxy '*' -F "file=@sample.ofd" \
  -o sample.pdf \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-pdf
```

### PDF 转 OFD

```http
POST /api/v1/convert/pdf-to-ofd
```

参数:

| 名称 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | `.pdf` 文件 |

成功返回: `application/octet-stream`

### OFD 转图片 ZIP

```http
POST /api/v1/convert/ofd-to-images
```

参数:

| 名称 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| file | file | 是 | - | `.ofd` 文件 |
| type | string | 否 | `png` | `png` 或 `jpg` |
| ppm | number | 否 | `15` | 渲染密度，范围 `4` 到 `40` |

成功返回: `application/zip`

### PDF 转图片 ZIP

```http
POST /api/v1/convert/pdf-to-images
```

参数:

| 名称 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| file | file | 是 | - | `.pdf` 文件 |
| type | string | 否 | `png` | `png` 或 `jpg` |
| dpi | number | 否 | `160` | 渲染分辨率，范围 `72` 到 `300` |

成功返回: `application/zip`

### OFD 转 HTML

```http
POST /api/v1/convert/ofd-to-html
```

参数:

| 名称 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | `.ofd` 文件 |

成功返回: `text/html`

说明: 该接口会先将 OFD 按页渲染为图片，再生成自包含 HTML。图片型 OFD 可以正常预览，但 HTML 中的文字不保证可复制；如需提取文字，请使用 `OFD 转文本`，图片型 OFD 需要 OCR。

### OFD 转 SVG ZIP

```http
POST /api/v1/convert/ofd-to-svg
```

参数:

| 名称 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| file | file | 是 | - | `.ofd` 文件 |
| ppm | number | 否 | `15` | 渲染密度，范围 `4` 到 `40` |

成功返回: `application/zip`

### OFD 转文本

```http
POST /api/v1/convert/ofd-to-text
```

参数:

| 名称 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | `.ofd` 文件 |

成功返回: `text/plain`

说明: 该接口只适合文字型 OFD。图片型 OFD 无法直接提取文字；如果文件是扫描件、图片页或路径化文字，可能返回提示文本。此类文件需要先接入 OCR 识别后再提取文字。

### 图片转 OFD

```http
POST /api/v1/convert/image-to-ofd
```

参数:

| 名称 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| file | file | 是 | - | `.png`、`.jpg`、`.jpeg` 或 `.bmp` 文件 |
| ppm | number | 否 | `15` | 渲染密度，范围 `4` 到 `40` |

成功返回: `application/octet-stream`

### 文本转 OFD

```http
POST /api/v1/convert/text-to-ofd
```

参数:

| 名称 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| file | file | 是 | - | `.txt` 文件 |
| fontSize | number | 否 | `12` | 字号，范围 `8` 到 `48` |

成功返回: `application/octet-stream`

## OFD 信息读取

```http
POST /api/v1/ofd/info
```

参数:

| 名称 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | `.ofd` 文件 |

成功响应:

```json
{
  "success": true,
  "filename": "sample.ofd",
  "size": 102400,
  "pages": 3,
  "hasSignature": false,
  "attachments": [],
  "pageSizes": [
    {
      "index": 0,
      "pageNo": 1,
      "width": 210.0,
      "height": 297.0
    }
  ]
}
```

## 错误响应

参数错误返回 `400`:

```json
{
  "success": false,
  "code": "BAD_REQUEST",
  "message": "只支持 .ofd 文件"
}
```

转换失败返回 `500`:

```json
{
  "success": false,
  "code": "CONVERT_FAILED",
  "message": "转换失败，输出文件为空"
}
```

## 当前未封装能力

OFDRW 还包含签章、文档合并/裁剪/重组、附件提取、水印、版式生成等能力。当前服务已封装稳定转换和信息读取接口；这些更偏业务流程的能力建议在明确输入输出规则后单独扩展。
