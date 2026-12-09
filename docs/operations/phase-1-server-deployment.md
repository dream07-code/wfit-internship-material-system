# 第一阶段服务器部署记录

日期：2026-12-09  
服务器：`47.105.49.152`  
部署项目：`wfit-internship`  
原项目：`studyhack-backend` / `algolens-backend.dream07.cn`，未修改。

## 部署结果

- Docker Engine：已安装并启动
- Docker Compose：已安装
- 项目目录：`/opt/wfit-internship`
- MySQL：独立容器，3306 不暴露公网
- 后端：独立容器，8080 仅容器网络访问
- 前端：Nginx 容器，已同时映射 80 和 8088
- 演示数据：未启用，使用生产 profile
- 初始化管理员：`admin01`
- 自动备份：每日 02:30，保留 14 天

## 访问地址

当前已验证可用：

`http://47.105.49.152/`

请求的 `http://47.105.49.152:8088` 在服务器内部已正常监听，但公网访问被云安全组/网络层拦截。8088 端口需要在阿里云安全组中放行后，原地址才会生效。

## 共存情况

原项目继续使用：

- Deno 服务：8000
- Cloudflare Tunnel：`algolens-backend.dream07.cn -> localhost:8000`

本项目使用：

- Docker 网络：`wfit-internship_default`
- 前端端口：80、8088
- 后端与 MySQL：仅内部访问

## 资源情况

- CPU：2 核
- 内存：约 1.7 GB
- Docker 容器内存限制：
  - MySQL：512 MB
  - 后端：640 MB
  - 前端：128 MB
- 数据盘：约 32 GB 可用

## 备份

`/opt/wfit-internship/backup.sh` 会备份 MySQL 和上传目录到 `/var/backups/wfit-internship`，每天 02:30 执行，保留 14 天。