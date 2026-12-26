# AI 接入与用户系统准备

本文说明 v0.0.30 起为「接入大模型解卦」与「用户登录 / 数据用于训练」做好的准备，以及后续落地的建议方案。

## 一、已实现的 AI 准备（客户端侧）

入口都在应用里，无需额外配置：

| 功能 | 位置 | 说明 |
| --- | --- | --- |
| 复制 AI 提示词 | 盘面 → 设置 → 「复制 AI 提示词」；或 保存与分享 → 「复制 AI 提示词」 | 复制一段完整的提示词：起卦信息、四柱旬空、卦主/占问、本卦变卦、编码、用神、世应卦体、六爻逐爻注解、逐爻详解、卦主解评，最后附输出要求。可直接粘贴给任意大模型。 |
| 导出 AI 数据 JSON | 保存与分享 → 「导出 AI 数据 JSON」 | 机器可读的整盘数据，字段见下。 |
| 导出训练 JSONL | 历史记录 → 「训练JSONL」 | 把历史记录逐条导出为 JSON Lines，含 `user` 字段，可作为后续微调 / 评测的语料。 |
| 用户标识 | 设置 → 「用户：xxx」 | 保存在 `<程序目录>\records\settings.properties` 的 `user` 键；写入提示词导出与训练 JSONL，用于区分数据归属。 |
| 神煞开关 | 设置 → 「显示神煞」 | 神煞（贵人/文昌/羊刃/驿马/桃花/华盖/将星/劫煞）只在「逐爻详解」里展示，不写进盘面行内注解；默认关闭。 |

### 整盘 JSON 字段（`LiuYaoAi.json`）

```
{
  "app": "六爻排盘",
  "version": "v0.0.30",
  "time": "2026-12-26 17:51",
  "pillars": { "year": "丙午", "month": "庚子", "day": "甲戌", "hour": "癸酉" },
  "xunKong": "戌亥",
  "question": "占问",
  "host": { "name": "张三", "gender": "男" },
  "ben": { "name": "泽水困", "palace": "兑", "element": "金", "shi": 1, "ying": 4 },
  "bian": { "name": "雷水解", "element": "木" },          // 无动爻时为 null
  "code": "6172c",                                         // 4 位卦象码 + 用神位码
  "yong": { "position": 3, "fu": false, "text": "第…爻 官鬼 · …" },
  "analysis": { "guaTi": "…", "shiYing": "…", "chartNotes": ["六合卦", "…"] },
  "rows": [                                               // 初爻 → 上爻
    {
      "position": 1,
      "shen": "朱雀", "relation": "妻财", "najia": "戊寅木", "element": "木",
      "yang": true, "moving": false, "shi": false, "ying": false,
      "kong": false, "tomb": false, "wangShuai": "相", "relTag": "用神",
      "notes": ["…"], "shenSha": ["桃花"],
      "fu": { "relation": "父母", "najia": "丁巳火", "position": 1 },
      "bian": null
    }
  ],
  "comment": "卦主解评",
  "detail": [ ["初爻详解行…"], ["…"], … ]                // 6 组
}
```

训练 JSONL 每行（`LiuYaoAi.trainingLine`）：

```
{"user":"Administrator","time":"2026-12-19 16:11","code":"6172c","name":"张三","gender":"男",
 "question":"10月运势","gua":"泽水困","bian":"雷水解","moving":"六二","values":[9,8,7,7,7,7],
 "comment":"解评文字"}
```

## 二、接入 AI 的下一步建议

1. **调用方式（推荐走服务端代理）**
   - 客户端把当前提示词发到自己的中转后端（`POST /ai/divine`），后端再用 OpenAI 兼容的 `POST /v1/chat/completions` 调模型；
   - API Key 只存在后端，避免客户端泄露；可统一限流、计费、日志、模型切换。
   - 若先做客户端直连：在设置里增加「接口地址 / Key / 模型」三项（保存到本机设置，不入库、不分享），并用 HTTPS 调用；提示词可直接复用 `LiuYaoAi.prompt(...)`。
2. **前端接入点**
   - 盘面「解评」卡按钮组里加「AI 解卦」→ 调后端 → 结果流式写入注释框（可回填到解评并随导出保存）；
   - 已存在 `checkUpdate` 的后台线程模式与 `PaperButton` / `msgDialog` 样式，可直接复用做「AI 解卦」窗口与进度态。
3. **输出约定**
   - 建议要求模型输出结构化 JSON（结论、依据、应期、置信度），便于展示与沉淀训练数据。
4. **缓存与引用**
   - 以「卦象编码 + 问题 + 时间 + 版本 + 模型」为键缓存结果；展示 AI 结论时注明模型与时间，避免与传统卦理混淆。

## 三、用户系统准备（可登录）

当前已有：

- `settings.properties` 的 `user` 键作为本地用户标识（默认取系统用户名，可在设置里修改）；
- 训练 JSONL 每条带 `user`；
- 所有记录存本机 `<程序目录>\records\history.tsv`，未做联网上报。

后续用户系统的最小方案：

1. **登录**
   - 方式：邮箱验证码 / 手机号验证码 / OAuth（GitHub、微信等）；
   - 登录后服务端签发短期 JWT 与刷新 token；客户端用 Java `Preferences` 或加密文件保存刷新 token（Windows 可走 DPAPI）；
   - 账号信息：`user_id`（UUID）、昵称、登录方式、创建时间、同意版本号。
2. **数据归属与同步**
   - `history.tsv` 每条记录加 `user_id`（或独立表）；登录后把本机记录批量同步到服务端，多端可拉取；
   - 接口建议：`POST /auth/login`、`GET /me`、`POST /records/sync`、`GET /records`、`DELETE /records/{id}`。
3. **数据再利用（训练 AI）的合规要点**
   - **明确同意**：首次启动或首次上传前弹出同意书（用途、范围、撤回方式），记录同意版本与时间；
   - **最小必要与匿名化**：姓名、问题里的可识别信息在入库前可提示用户勾选是否脱敏；训练导出默认去掉 `name`，`user` 用哈希或随机 ID；
   - **可退出 / 可删除**：设置里「贡献数据用于改进」开关（默认关），关闭后可一键删除已上传数据；
   - **安全**：HTTPS、服务端加密存储、访问审计、训练集与生产库隔离，仅用授权数据训练；
   - **标注闭环**：AI 解卦结果可作为候选标签，保留人工修正（卦主解评）作为高质量标注。
4. **数据库表（建议）**
   - `users(id, nickname, login_type, created_at, consent_version, consent_at)`
   - `records(id, user_id, millis, values_json, gua, bian, moving, question, name, gender, code, yong, comment, updated_at)`
   - `datasets(id, name, algorithm, consent_only, created_at, record_count)`
   - `records` 上建 `(user_id, millis)` 索引；`datasets` 只存指向已授权记录的快照/引用。
5. **落地顺序建议**
   - ① 服务器与账号（注册/登录/会话）→ ② 记录同步与删除 → ③ 同意开关与脱敏 → ④ 后台导出训练集 → ⑤ 客户端接入 AI 解卦。

## 四、隐私与合规提示

- 应用当前的本地使用不需要联网账号；未登录时保持「仅本机」行为不变。
- 任何上传（记录同步、训练数据）都必须先取得用户明确同意，且提供撤回与删除入口。
- 训练语料导出前建议在设置里显示「本次导出的记录条数与包含字段」，让用户知情。
