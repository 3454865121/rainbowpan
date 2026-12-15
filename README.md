# RainbowPan — 彩虹云盘 完整方案

一套可自建的网盘系统，包含 **PHP 后端**、**Android 客户端** 和 **Android 管理端**。

后端基于彩虹外链网盘改造，前端为 Kotlin + AndroidX 原生 View 实现。

---

## 目录结构

```
.
├── backend/           PHP 后端（PHP 8.2 + MySQL）
│   ├── admin/         管理后台
│   ├── includes/      公共代码与第三方 SDK
│   ├── install/       安装脚本与数据库结构
│   └── *.php          入口文件
├── android-app/       Android 客户端（Kotlin + AndroidX 原生 View）
└── android-admin/     Android 管理端（WebView 外壳）
```

---

## 功能

### 客户端

- 文件列表、分页、下拉刷新、搜索
- 文件详情、图片/视频/音频/文本预览、压缩包在线浏览
- 下载（OSS 直链）、复制链接、删除（二次确认）
- 上传（OSS 直传 + 分块回退，支持公开 / 隐藏 / 加密）
- 回收站、收藏、浏览记录
- 分享（单文件 + 文件夹 + 二维码）
- 文件夹管理（浏览 / 新建 / 重命名 / 删除 / 移动）
- 批量操作（多选删除 / 移动）
- 文件评论
- 邮箱登录、QQ 头像、昼夜主题
- 应用内更新

### 管理端

WebView 外壳承载完整管理后台：仪表盘、文件管理、用户管理、站点设置、存储设置、上传规则、App 更新发布。

### 后端

- 多存储支持：本地 / 阿里云 OSS / 腾讯云 / 七牛 / 又拍云
- 分块上传与断点续传
- 文件回收站（30 天）
- 文件夹分享页（访客免登录浏览）
- 邮箱注册登录（SMTP 验证码）
- 设备管理（登录设备列表与远程下线）
- 下载登录开关

---

## 部署后端

### 环境要求

- PHP 8.2+（需 `pdo_mysql`、`curl`、`mbstring`、`openssl`、`zip`、`gd`）
- MySQL 5.7+ / MariaDB 10.3+
- Nginx 或 Apache
- 建议 2 核 2G 以上

### 步骤

1. **上传代码**

```bash
# 把 backend/ 目录下的文件全部上传到站点根目录
# 例如 /www/wwwroot/your-site.com/
```

2. **创建数据库**

```bash
mysql -u root -p -e "CREATE DATABASE rainbowpan DEFAULT CHARSET utf8mb4;"
mysql -u root -p rainbowpan < backend/install/schema.sql
```

3. **配置数据库连接**

```bash
cp backend/config.example.php backend/config.php
# 编辑 config.php，填入数据库地址、用户名、密码、库名
```

4. **配置站点**

访问 `https://your-site.com/install/` 走安装向导，或手动在 `pre_config` 表写入基础配置。

至少需要设置：

| 配置项 | 说明 |
|---|---|
| `syskey` | 随机字符串，用于 cookie 与验证码签名 |
| `admin_user` / `admin_pwd` | 后台登录账号密码 |
| `title` | 站点名称 |
| `storage` | 存储方式：`local` 或 `oss` |
| `oss_ak` / `oss_sk` / `oss_endpoint` / `oss_bucket` | 用 OSS 时填写 |

生成 `syskey`：

```bash
php -r "echo bin2hex(random_bytes(16));"
```

5. **配置邮件（可选）**

```bash
cp backend/private-config/email_config.example.php /path/outside/webroot/email_config.php
# 填入 SMTP 信息，然后在 pre_config 或环境变量中设置 EMAIL_AUTH_CONFIG
# 指向该文件的绝对路径（必须在站点目录之外）
```

6. **设置目录权限**

```bash
chown -R www:www /www/wwwroot/your-site.com
chmod -R 755 /www/wwwroot/your-site.com
```

7. **Nginx 参考配置**

```nginx
server {
    listen 443 ssl http2;
    server_name your-site.com;
    root /www/wwwroot/your-site.com;
    index index.php;

    client_max_body_size 50m;

    location / {
        try_files $uri $uri/ /index.php?$query_string;
    }

    location ~ \.php$ {
        fastcgi_pass unix:/tmp/php-cgi-82.sock;
        fastcgi_index index.php;
        include fastcgi_params;
        fastcgi_param SCRIPT_FILENAME $document_root$fastcgi_script_name;
        fastcgi_read_timeout 300;
    }

    # 拦截敏感目录
    location ~* /(\.git|\.svn|\.env|config\.php|private-config)/ {
        deny all;
    }
}
```

---

## 编译客户端

### 环境要求

- JDK 17
- Android SDK（compileSdk 36）
- Gradle 8.14（仓库自带 wrapper）

### 步骤

1. **配置站点地址**

编辑 `android-app/app/src/main/java/cn/ju0/rainbowpan/Config.kt`：

```kotlin
const val DEFAULT_SITE = "https://your-site.com/"
```

客户端也支持在「我的」页面运行时修改站点地址，所以不改也能用。

2. **配置签名**

在 `android-app/local.properties` 中写入：

```properties
sdk.dir=/path/to/android-sdk
RELEASE_STORE_FILE=/path/to/your-release.jks
```

然后通过环境变量传入密码：

```bash
export RELEASE_STORE_PASSWORD=your_store_password
export RELEASE_KEY_ALIAS=your_key_alias
export RELEASE_KEY_PASSWORD=your_key_password
```

没有配置签名时，`assembleRelease` 会产出未签名包，`assembleDebug` 不受影响。

3. **生成密钥库（首次）**

```bash
keytool -genkeypair -v \
  -keystore your-release.jks \
  -alias your_key_alias \
  -keyalg RSA -keysize 2048 -validity 10000
```

4. **编译**

```bash
cd android-app
./gradlew :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

管理端同理：

```bash
cd android-admin
./gradlew :app:assembleRelease
```

---

## 应用内更新

后端提供两个清单接口：

| 接口 | 说明 |
|---|---|
| `app_release.php` | 推荐使用，读取 `pre_config.app_release_simple` |
| `app_update.php` | 旧接口，兼容用 |

清单格式：

```json
{
  "enabled": true,
  "manifest": {
    "version": "9.0.0",
    "url": "https://your-site.com/releases/app.apk",
    "sha256": "安装包 SHA-256",
    "size": 1989528,
    "notes": "更新说明"
  }
}
```

客户端下载后会校验 SHA-256，不匹配则拒绝安装。

---

## 设计说明

### 为什么解析 HTML 而不只用 JSON 接口

上游 V5.7 的 `ajax.php` 只提供上传相关接口，文件列表与详情必须从页面解析。客户端对两套 HTML 结构都做了兼容：

- 新版（2026-12 改版）：`.pub-item` 卡片、`<dl class="fv-kv">` 详情
- 旧版：`<tr><td>` 表格、`<th>标签：</td><td>` 详情

解析入口在 `data/Api.kt`，先试新版，失败回退旧版。

### 上传为什么要直传

分块上传的最后一块需要服务端合并全部临时块、计算 MD5、再上传到对象存储。600MB 文件在 PHP-FPM 默认 100 秒超时下必然 502。

改为客户端直传 OSS 后，服务器只负责签名和登记数据库，不再搬运数据。直传失败时自动回退到分块上传。

---

## 安全须知

部署前请务必：

- 修改 `admin_user` / `admin_pwd` 默认值
- 生成强随机 `syskey`
- 把 `config.php` 放到版本控制之外（已在 `.gitignore`）
- 邮件配置放在站点目录之外
- 生产环境关闭 `display_errors`
- 为下载接口配置合理的限流

---

## 许可

后端衍生于彩虹外链网盘，遵循其原始许可。客户端与管理端代码为本项目新增。

使用前请确认符合你所在地区的法律法规。


## Android 客户端架构

当前客户端已迁移为 AndroidX 原生 View 体系，不依赖 Jetpack Compose：

- 原生 `Activity` + `LinearLayout` / `ScrollView` / `FrameLayout`
- Liquid Glass 风格半透明卡片、胶囊按钮与底部导航
- `androidx.dynamicanimation` 弹簧缩放反馈
- Android 15/16 edge-to-edge system bar Insets
- 原生 `VideoView`、`ImageView` 矩阵缩放、`WebView` 仅用于文本/兼容内容

原生 UI 设计目标是 iOS 26 的 Liquid Glass 视觉语言与 AndroidX 控件行为结合；业务 API、OSS 直传、文件夹、分享、评论等保持不变。
