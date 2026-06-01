# OFD Converter Service

一个基于 Spring Boot + OFDRW 的 OFD/PDF/图片/HTML/TXT 转换服务，提供 Web 页面和 HTTP API，适合内网部署后给业务系统对接。

## 功能

- OFD 转 PDF
- PDF 转 OFD
- OFD 转图片 ZIP
- PDF 转图片 ZIP
- OFD 转 HTML
- OFD 转 SVG ZIP
- OFD 转文本 TXT
- 图片转 OFD
- 文本转 OFD
- OFD 信息读取

说明：

- OFD 转 HTML 使用“按页渲染图片并内嵌到 HTML”的方式，适合预览，图片型 OFD 也能打开查看。
- OFD 转文本只适合文字型 OFD。图片型 OFD 无法直接提取文字，需要 OCR。

## 快速启动：源码部署

环境要求：

- JDK 8 或更高，推荐 JDK 17
- Maven 3.6 或更高

```bash
chmod +x build.sh start.sh stop.sh
./build.sh
./start.sh
```

也可以使用一键后台启动脚本，脚本会自动构建、停止旧进程、启动服务并做健康检查：

```bash
chmod +x deploy-start.sh
./deploy-start.sh
```

访问：

```text
http://服务器IP:5006/
```

健康检查：

```bash
curl http://127.0.0.1:5006/api/v1/health
```

停止服务：

```bash
./stop.sh
```

## 快速启动：Docker Compose

```bash
docker compose up -d --build
```

查看日志：

```bash
docker compose logs -f
```

停止：

```bash
docker compose down
```

如果目标机器访问 Docker Hub 或 Maven Central 不稳定，可以先源码构建 jar，再用运行时镜像打包：

```bash
./build.sh
docker build -f Dockerfile.runtime -t ofd-converter-service:1.1.0 .
```

## 配置

配置优先级：启动命令里的环境变量 > `src/main/resources/application.properties` 默认值。

源码部署或直接运行 jar 时，在启动命令前加环境变量即可：

```bash
PORT=8080 \
WORK_DIR=/data/ofd-work \
MAX_CONCURRENT_CONVERSIONS=10 \
MAX_FILE_SIZE=200MB \
MAX_REQUEST_SIZE=300MB \
java -jar target/ofd-converter-service.jar
```

使用 `start.sh` 时同样写在脚本前：

```bash
PORT=8080 MAX_CONCURRENT_CONVERSIONS=10 MAX_FILE_SIZE=200MB MAX_REQUEST_SIZE=300MB ./start.sh
```

Docker Compose 部署时，在 `docker-compose.yml` 的 `environment` 段修改。

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| PORT | 5006 | 服务端口 |
| HOST | 0.0.0.0 | 监听地址 |
| WORK_DIR | runtime/java-work | 临时转换目录 |
| MAX_CONCURRENT_CONVERSIONS | 5 | 最大同时转换任务数，超出返回 429 |
| MAX_FILE_SIZE | 100MB | 单文件上传大小 |
| MAX_REQUEST_SIZE | 100MB | 请求上传大小 |
| ALLOWED_ORIGINS | * | CORS 允许来源，生产环境可改成指定域名 |

默认值在这里：

```text
src/main/resources/application.properties
```

字体不要放进 jar。部署机器上安装到系统字体目录，例如：

```bash
mkdir -p /usr/local/share/fonts/ofd
cp *.ttf *.ttc *.otf /usr/local/share/fonts/ofd/
fc-cache -fv /usr/local/share/fonts/ofd
```

安装或更新字体后需要重启服务。

## 文档

- 部署文档：[README_LINUX.md](./README_LINUX.md)
- API 文档：[API.md](./API.md)

## 技术栈

- Java 8+
- Spring Boot 2.7.18
- OFDRW 2.3.9
- Apache PDFBox 2.0.27
