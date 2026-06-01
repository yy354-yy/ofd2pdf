# OFD Converter Service API

本文档说明 OFD/PDF/图片/TXT 转换服务的 HTTP 接口、上传参数、返回结构、文件落盘行为和调用示例。

默认服务地址：

```text
http://127.0.0.1:5006
```

## 基础入口

| 功能 | 地址 |
| --- | --- |
| Web 工作台 | `GET /` |
| Swagger UI | `GET /swagger-ui.html` |
| OpenAPI JSON | `GET /v3/api-docs` |
| 健康检查 | `GET /api/v1/health` |
| 能力清单 | `GET /api/v1/capabilities` |

## 请求格式

所有转换接口都使用：

```text
Content-Type: multipart/form-data
```

上传文件字段分两类：

| 字段 | 说明 |
| --- | --- |
| `file` | 单文件上传 |
| `files` | 多文件上传。同一个字段名重复传多次，例如 `-F files=@a.ofd -F files=@b.ofd` |

## 文件落盘与清理

服务会把上传文件和转换结果临时写入工作目录：

```text
WORK_DIR
```

默认值：

```text
runtime/java-work
```

每次请求会创建独立临时任务目录。接口响应流式返回结果后，会自动清理该任务目录。

因此：

- 转换结果不会长期保存在服务端。
- 调用方应保存接口返回的文件内容。
- 如果转换过程中服务异常退出，可能留下临时目录，可定期清理 `WORK_DIR`。

修改工作目录示例：

```bash
WORK_DIR=/data/ofd-work java -jar ofd-converter-service.jar
```

## 通用返回

### 文件下载接口

大多数转换接口返回文件流。

常见响应头：

| Header | 说明 |
| --- | --- |
| `Content-Type` | 返回文件类型，例如 `application/pdf`、`application/zip`、`text/plain` |
| `Content-Disposition` | 附件下载文件名 |
| `Content-Length` | 文件大小，单位字节 |

成功示例：

```http
HTTP/1.1 200 OK
Content-Type: application/pdf
Content-Disposition: attachment; filename*=UTF-8''demo.pdf
Content-Length: 123456
```

### JSON 接口

健康检查、能力清单、OFD 信息读取返回 JSON。

### 错误响应

异常时返回 JSON，结构通常为：

```json
{
  "success": false,
  "message": "错误原因"
}
```

常见状态码：

| 状态码 | 说明 |
| --- | --- |
| `200` | 成功 |
| `400` | 参数错误、文件为空、格式不支持 |
| `413` | 上传文件或请求体超过限制 |
| `429` | 超过最大并发转换数 |
| `500` | 转换失败或服务内部错误 |

## 通用参数

### pageRange

支持页码范围的接口均使用 1 起始页码：

| 值 | 说明 |
| --- | --- |
| `all` | 全部页面 |
| `1` | 第 1 页 |
| `1-3` | 第 1 到第 3 页 |
| `1,3,5` | 第 1、3、5 页 |
| `3,1,2` | 按指定顺序输出 |
| `1,2,2` | 允许重复页面 |

默认值：

```text
all
```

### type

图片输出格式：

| 接口 | 可选值 | 默认值 |
| --- | --- | --- |
| OFD 转图片 | `png`、`jpg`、`bmp` | `png` |
| PDF 转图片 | `png`、`jpg` | `png` |

### ppm

OFD 渲染清晰度，每毫米像素数。

| 默认值 | 范围 |
| --- | --- |
| `15` | `4` 到 `40` |

数值越大越清晰，输出文件也越大、转换更慢。

### dpi

PDF 渲染清晰度。

| 默认值 | 建议范围 |
| --- | --- |
| `160` | `72` 到 `300` |

### 字体相关

接口不接收字体文件。字体需要安装在部署机器的系统字体目录，例如：

```bash
mkdir -p /usr/local/share/fonts/ofd
cp *.ttf *.ttc *.otf /usr/local/share/fonts/ofd/
fc-cache -fv /usr/local/share/fonts/ofd
```

安装或更新字体后重启服务。

## 系统接口

### 健康检查

```http
GET /api/v1/health
```

返回：

```json
{
  "success": true,
  "service": "ofd-converter-java-service",
  "java": "17.0.18",
  "os": "Linux amd64"
}
```

字段说明：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `success` | boolean | 服务是否可用 |
| `service` | string | 服务标识 |
| `java` | string | Java 版本 |
| `os` | string | 操作系统信息 |

### 能力清单

```http
GET /api/v1/capabilities
```

返回服务当前能力、规划能力等信息。该接口主要用于运维核对和前端展示。

示例：

```bash
curl http://127.0.0.1:5006/api/v1/capabilities
```

## 单文件转换接口

### OFD 转 PDF

```http
POST /api/v1/convert/ofd-to-pdf
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.ofd` 文件 |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/pdf` |
| 文件扩展名 | `.pdf` |

示例：

```bash
curl -F "file=@demo.ofd" \
  -F "pageRange=1-3" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-pdf \
  -o demo.pdf
```

### PDF 转 OFD

```http
POST /api/v1/convert/pdf-to-ofd
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.pdf` 文件 |
| `pageRange` | string | 否 | `all` | 页码范围 |
| `copyAttachments` | boolean | 否 | `true` | 是否复制 PDF 附件 |
| `copyBookmarks` | boolean | 否 | `true` | 是否复制 PDF 书签 |
| `uupmm` | number | 否 | `0` | OFDRW 内部单位换算参数。`0` 表示使用默认值，一般不需要传 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/octet-stream` |
| 文件扩展名 | `.ofd` |

示例：

```bash
curl -F "file=@demo.pdf" \
  -F "pageRange=all" \
  -F "copyAttachments=true" \
  -F "copyBookmarks=true" \
  http://127.0.0.1:5006/api/v1/convert/pdf-to-ofd \
  -o demo.ofd
```

### OFD 转图片 ZIP

```http
POST /api/v1/convert/ofd-to-images
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.ofd` 文件 |
| `type` | string | 否 | `png` | `png`、`jpg`、`bmp` |
| `ppm` | number | 否 | `15` | 每毫米像素数 |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/zip` |
| 文件扩展名 | `.zip` |

ZIP 内通常包含每页图片文件。

示例：

```bash
curl -F "file=@demo.ofd" \
  -F "type=png" \
  -F "ppm=15" \
  -F "pageRange=all" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-images \
  -o ofd-images.zip
```

### PDF 转图片 ZIP

```http
POST /api/v1/convert/pdf-to-images
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.pdf` 文件 |
| `type` | string | 否 | `png` | `png`、`jpg` |
| `dpi` | number | 否 | `160` | 渲染 DPI |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/zip` |
| 文件扩展名 | `.zip` |

示例：

```bash
curl -F "file=@demo.pdf" \
  -F "type=png" \
  -F "dpi=160" \
  -F "pageRange=1-2" \
  http://127.0.0.1:5006/api/v1/convert/pdf-to-images \
  -o pdf-images.zip
```

### OFD 转 HTML

```http
POST /api/v1/convert/ofd-to-html
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.ofd` 文件 |
| `mode` | string | 否 | `standard` | `standard` 或 `image` |
| `pageRange` | string | 否 | `all` | 页码范围 |

模式说明：

| mode | 说明 |
| --- | --- |
| `standard` | 使用 OFDRW HTMLExporter |
| `image` | 将页面渲染为图片后内嵌到 HTML，兼容性更强但文本不可复制 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `text/html` |
| 文件扩展名 | `.html` |

示例：

```bash
curl -F "file=@demo.ofd" \
  -F "mode=image" \
  -F "pageRange=all" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-html \
  -o demo.html
```

### OFD 转 SVG ZIP

```http
POST /api/v1/convert/ofd-to-svg
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.ofd` 文件 |
| `ppm` | number | 否 | `15` | 每毫米像素数 |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/zip` |
| 文件扩展名 | `.zip` |

示例：

```bash
curl -F "file=@demo.ofd" \
  -F "ppm=15" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-svg \
  -o svg-pages.zip
```

### OFD 转 TXT

```http
POST /api/v1/convert/ofd-to-text
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.ofd` 文件 |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `text/plain` |
| 文件扩展名 | `.txt` |

说明：只适合文字型 OFD。图片型 OFD 可能提取为空。

示例：

```bash
curl -F "file=@demo.ofd" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-text \
  -o demo.txt
```

### 单图转 OFD

```http
POST /api/v1/convert/image-to-ofd
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | 图片文件，支持 `png`、`jpg`、`jpeg`、`bmp` |
| `ppm` | number | 否 | `15` | 每毫米像素数 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/octet-stream` |
| 文件扩展名 | `.ofd` |

示例：

```bash
curl -F "file=@demo.png" \
  -F "ppm=15" \
  http://127.0.0.1:5006/api/v1/convert/image-to-ofd \
  -o image.ofd
```

### 多图转多页 OFD

```http
POST /api/v1/convert/images-to-ofd
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `files` | file[] | 是 | - | 多张图片，字段名重复传递 |
| `ppm` | number | 否 | `15` | 每毫米像素数 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/octet-stream` |
| 文件扩展名 | `.ofd` |

示例：

```bash
curl -F "files=@page1.png" \
  -F "files=@page2.jpg" \
  -F "ppm=15" \
  http://127.0.0.1:5006/api/v1/convert/images-to-ofd \
  -o images.ofd
```

### TXT 转 OFD

```http
POST /api/v1/convert/text-to-ofd
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.txt` 文本文件 |
| `fontSize` | number | 否 | `12` | 字号，范围 `8` 到 `48` |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/octet-stream` |
| 文件扩展名 | `.ofd` |

示例：

```bash
curl -F "file=@demo.txt" \
  -F "fontSize=12" \
  http://127.0.0.1:5006/api/v1/convert/text-to-ofd \
  -o text.ofd
```

## OFD 信息读取

```http
POST /api/v1/ofd/info
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `file` | file | 是 | - | `.ofd` 文件 |

返回：

```json
{
  "success": true,
  "filename": "demo.ofd",
  "safeFilename": "demo.ofd",
  "size": 12345,
  "sha256": "8f434346648f6b96df89dda901c5176b10a6d83961dd3c1ac88b59b2dc327aa4",
  "pages": 2,
  "hasSignature": false,
  "attachments": [],
  "pageSizes": [
    {
      "page": 1,
      "width": 210.0,
      "height": 297.0
    }
  ],
  "textExtractable": true
}
```

字段说明：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `success` | boolean | 是否读取成功 |
| `filename` | string | 上传文件名 |
| `safeFilename` | string | 服务端安全文件名 |
| `size` | number | 上传文件大小，单位字节 |
| `sha256` | string | 文件 SHA-256 |
| `pages` | number | 页数 |
| `hasSignature` | boolean | 是否检测到签名信息 |
| `attachments` | array | 附件列表 |
| `pageSizes` | array | 页面尺寸列表 |
| `textExtractable` | boolean | 是否可提取文本 |

示例：

```bash
curl -F "file=@demo.ofd" \
  http://127.0.0.1:5006/api/v1/ofd/info
```

## 批量转换接口

### 批量 OFD 转 PDF ZIP

```http
POST /api/v1/batch/ofd-to-pdf
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `files` | file[] | 是 | - | 多个 `.ofd` 文件 |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/zip` |
| 文件扩展名 | `.zip` |

示例：

```bash
curl -F "files=@a.ofd" \
  -F "files=@b.ofd" \
  -F "pageRange=all" \
  http://127.0.0.1:5006/api/v1/batch/ofd-to-pdf \
  -o batch-pdf.zip
```

### 批量 OFD 转图片 ZIP

```http
POST /api/v1/batch/ofd-to-images
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `files` | file[] | 是 | - | 多个 `.ofd` 文件 |
| `type` | string | 否 | `png` | `png`、`jpg`、`bmp` |
| `ppm` | number | 否 | `15` | 每毫米像素数 |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/zip` |
| 文件扩展名 | `.zip` |

示例：

```bash
curl -F "files=@a.ofd" \
  -F "files=@b.ofd" \
  -F "type=png" \
  -F "ppm=15" \
  http://127.0.0.1:5006/api/v1/batch/ofd-to-images \
  -o batch-images.zip
```

### 批量 PDF 转图片 ZIP

```http
POST /api/v1/batch/pdf-to-images
```

上传参数：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `files` | file[] | 是 | - | 多个 `.pdf` 文件 |
| `type` | string | 否 | `png` | `png`、`jpg` |
| `dpi` | number | 否 | `160` | 渲染 DPI |
| `pageRange` | string | 否 | `all` | 页码范围 |

返回：

| 内容 | 值 |
| --- | --- |
| `Content-Type` | `application/zip` |
| 文件扩展名 | `.zip` |

示例：

```bash
curl -F "files=@a.pdf" \
  -F "files=@b.pdf" \
  -F "type=png" \
  -F "dpi=160" \
  http://127.0.0.1:5006/api/v1/batch/pdf-to-images \
  -o batch-pdf-images.zip
```

## 完整调用例子

以下例子演示从 TXT 生成 OFD，再转成 PDF 和图片：

```bash
cat > demo.txt <<'EOF'
OFD Converter Service
中文测试：简体字显示
EOF

curl -F "file=@demo.txt" \
  -F "fontSize=12" \
  http://127.0.0.1:5006/api/v1/convert/text-to-ofd \
  -o demo.ofd

curl -F "file=@demo.ofd" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-pdf \
  -o demo.pdf

curl -F "file=@demo.ofd" \
  -F "type=png" \
  -F "ppm=15" \
  http://127.0.0.1:5006/api/v1/convert/ofd-to-images \
  -o demo-images.zip
```

## 上传限制与并发

默认限制：

| 配置 | 默认值 | 说明 |
| --- | --- | --- |
| `MAX_FILE_SIZE` | `100MB` | 单个上传文件大小 |
| `MAX_REQUEST_SIZE` | `100MB` | 单次请求总大小 |
| `MAX_CONCURRENT_CONVERSIONS` | `5` | 最大同时转换任务数 |

jar 启动示例：

```bash
MAX_FILE_SIZE=200MB \
MAX_REQUEST_SIZE=300MB \
MAX_CONCURRENT_CONVERSIONS=10 \
java -jar ofd-converter-service.jar
```

Docker Compose 部署时在 `docker-compose.yml` 的 `environment` 中修改。

## 注意事项

- 批量接口的 `files` 字段需要重复传递，不是传 JSON 数组。
- 文件下载接口返回的是二进制流，调用方必须用 `-o` 或等价方式保存。
- 字体由系统环境提供，不通过接口上传。
- 转换结果默认不在服务端长期保存。
- 图片型 OFD 的文本提取结果可能为空。
