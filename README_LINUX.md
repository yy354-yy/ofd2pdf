# OFD Converter Service 部署说明

本项目提供两种部署方式：

- 源码部署：适合已有 JDK/Maven 的 Linux 服务器。
- Docker 部署：适合在 x86_64 或 ARM64 机器上统一部署。

默认服务端口为 `5006`，启动后访问：

```text
http://服务器IP:5006/
```

接口文档见 [API.md](./API.md)。

## 一、源码部署

### 1. 环境要求

- Linux 服务器
- JDK 8 或更高，推荐 JDK 17
- Maven 3.6 或更高

检查命令：

```bash
java -version
mvn -version
```

### 2. 构建

```bash
cd /opt/ofd-converter-service
chmod +x build.sh start.sh stop.sh deploy-start.sh
./build.sh
```

构建产物：

```text
target/ofd-converter-service.jar
```

### 3. 启动

```bash
./start.sh
```

也可以一键后台启动。该脚本会自动构建、停止旧进程、检查端口、后台启动并执行健康检查：

```bash
./deploy-start.sh
```

健康检查：

```bash
curl http://127.0.0.1:5006/api/v1/health
```

### 4. 停止

```bash
./stop.sh
```

### 5. 查看日志

```bash
tail -f logs/java-service.out.log
tail -f logs/java-service.err.log
```

### 6. 修改端口和工作目录

```bash
PORT=8080 WORK_DIR=/data/ofd-work ./start.sh
```

可用环境变量：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| PORT | 5006 | 服务端口 |
| HOST | 0.0.0.0 | 监听地址 |
| WORK_DIR | runtime/java-work | 临时转换目录 |
| MAX_FILE_SIZE | 100MB | 单文件上传大小 |
| MAX_REQUEST_SIZE | 100MB | 请求上传大小 |

## 二、Docker Compose 部署

### 1. 环境要求

- Docker 20+
- Docker Compose v2+

检查命令：

```bash
docker version
docker compose version
```

### 2. 构建并启动

```bash
cd /opt/ofd-converter-service
docker compose up -d --build
```

查看状态：

```bash
docker compose ps
```

查看日志：

```bash
docker compose logs -f
```

访问：

```text
http://服务器IP:5006/
```

健康检查：

```bash
curl http://127.0.0.1:5006/api/v1/health
```

### 3. 停止

```bash
docker compose down
```

### 4. 数据目录

Compose 默认把容器内 `/data` 挂载到：

```text
./runtime/docker-data
```

转换临时目录为：

```text
/data/java-work
```

## 三、直接 Docker 构建运行

构建镜像：

```bash
docker build -t ofd-converter-service:1.1.0 .
```

如果服务器访问 Docker Hub 或 Maven Central 不稳定，可以先在源码环境构建 jar，再用运行时 Dockerfile 打包：

```bash
./build.sh
docker build -f Dockerfile.runtime -t ofd-converter-service:1.1.0 .
```

运行容器：

```bash
docker run -d \
  --name ofd-converter-service \
  --restart unless-stopped \
  -p 5006:5006 \
  -e PORT=5006 \
  -e HOST=0.0.0.0 \
  -e WORK_DIR=/data/java-work \
  -e JAVA_OPTS="-Xms256m -Xmx1024m -Djava.awt.headless=true" \
  -v "$PWD/runtime/docker-data:/data" \
  ofd-converter-service:1.1.0
```

停止并删除容器：

```bash
docker rm -f ofd-converter-service
```

## 四、构建 AMD64/ARM64 多架构镜像

Dockerfile 使用的基础镜像 `maven:3.9.6-eclipse-temurin-17` 和 `eclipse-temurin:17-jre` 支持常见 `linux/amd64` 与 `linux/arm64` 架构。

首次启用 buildx：

```bash
docker buildx create --use --name multiarch-builder
docker buildx inspect --bootstrap
```

构建多架构镜像：

```bash
chmod +x docker-buildx.sh
IMAGE=ofd-converter-service:1.1.0 ./docker-buildx.sh
```

如果要推送到镜像仓库：

```bash
docker buildx build \
  --platform linux/amd64,linux/arm64 \
  -t registry.example.com/ofd-converter-service:1.1.0 \
  --push \
  .
```

## 五、常见问题

### 端口被占用

源码部署：

```bash
ss -ltnp | grep 5006
./stop.sh
```

Docker 部署：

```bash
docker compose ps
docker compose down
```

### 外部无法访问

检查服务器防火墙或云安全组是否放行 `5006` 端口。

### 图片型 OFD 转文本没有文字

图片型 OFD 无法直接提取文字，需要 OCR。当前 `OFD 转文本` 接口只适合文字型 OFD。
