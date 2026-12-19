## 六爻排盘 v0.0.28

- 修 /silent 静默安装完成后安装器窗口不退出：成功分支在 busy 仍为 true 时调用 Close() 被 FormClosing 取消；改为在 finally 里（busy=false 后）自动关闭，应用内更新的「下载并安装」流程因此可完整结束
