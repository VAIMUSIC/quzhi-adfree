# libs

构建前请把 **Xposed API 82** 的 jar 放到这个目录，文件名 `xposed-api-82.jar`（不随仓库提交）：

```bash
curl -L -o libs/xposed-api-82.jar \
  https://maven.aliyun.com/repository/public/de/robv/android/xposed/api/82/api-82.jar
```

或从官方 Maven 仓库获取 `de.robv.android.xposed:api:82`。该 jar 仅用于编译（`compileOnly`），
不会被打进最终 APK——运行时由 LSPosed 提供 `de.robv.android.xposed.*` 类。
