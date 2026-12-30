# Pull Request 评审记录

| 项目信息 | 内容 |
|---|---|
| 项目名称 | 非遗文创作品展示与电商（拾遗 SHIYI） |
| 题目编号 / 难度 | `AX.17B` / 综合 |
| 学号 / 姓名 | 24110741095 / 崔越 |
| 仓库 | `https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue` |
| 记录时间 | 2026-12-30 |
| 关联文档 | `README.md` 提交规范、`docs/过程/评语整改台账.md`（O-06）、`docs/工程总结报告.md` |

> 说明：本项目为一人一题独立完成。课程节点三至节点六期间的功能分支（`feature/*`、`fix/*`、`docs/*`）在本地按模块拆分提交后合入 `main`，当时未在 GitHub 上创建 Pull Request；本轮按评分参考「功能分支 ≥5、PR ≥5」补齐 PR 流程，所有 PR 均针对真实改动从 `main` 切出分支，经自查后合并回 `main`，提交号与合并记录可在 GitHub 与 `git log` 中核对。

## 1. 目的与范围

- 将课程迭代中的改动以 Pull Request 形式留痕：每个 PR 包含独立分支、单一主题的改动、评审检查清单核对结果与合并提交。
- 既有分支已合入 `main`（均为 `main` 的祖先提交），无法再向 `main` 发起有效 PR；因此本批 PR 选取尚未成文的真实待办（PR 评审记录、答辩前彩排检查清单、AI 日志留痕、工程总结与 README 状态同步、PR 记录回填）逐项建分支提交，不虚构历史、不重复提交已有代码。

## 2. Pull Request 工作流

1. 从最新 `main` 切出分支：功能/修复/文档/测试/重构/构建分别使用 `feat/`、`fix/`、`docs/`、`test/`、`refactor/`、`chore/` 前缀，名称使用小写短横线。
2. 提交信息遵循 `类型(范围): 说明`（如 `docs(process): 新增 Pull Request 评审记录`），一个提交只做一件事。
3. 推送分支后创建 PR，目标分支为 `main`；PR 描述写清「改动内容 / 原因 / 验证方式 / 关联文档与提交」。
4. 按第 3 节检查清单自查，确认无误后在 GitHub 合并 PR（保留合并记录），同步本地 `main` 并删除已合并分支。
5. 涉及版本节点的改动在合并后同步标签（`v0.1`、`v0.2`、`v0.3`、`v0.5`、`v1.0`）并推送。

## 3. PR 评审检查清单

| 序号 | 检查项 | 通过标准 |
|---|---|---|
| 1 | 改动范围 | 单一主题、文件范围与 PR 描述一致，无无关改动；不影响既有功能 |
| 2 | 提交规范 | 提交信息符合 `类型(范围): 说明`，拆分粒度合理 |
| 3 | 文档同步 | 涉及数字/结论/状态的表述与仓库实际一致（用例数、单测数、AI_LOG 条数、标签与分支状态） |
| 4 | 构建与测试 | 仅文档改动时核对引用路径与命令；涉及代码时在虚拟机执行 `mvn -B test`、部署与 `deploy/verify.sh` |
| 5 | 安全与敏感信息 | 不含密码、Token、内网凭据等敏感内容；不降低已有安全校验 |
| 6 | 可回滚 | 改动可通过 `git revert` 或重新部署上一版 WAR 回退，不破坏初始化脚本与数据脚本 |

## 4. 既有功能分支合并记录（本地合入，未走 GitHub PR）

以下分支均已合入 `main`，提交为分支末端提交，可按提交号在 `git log` 中核对：

| 分支 | 末端提交 | 日期 | 内容 | 合入方式 |
|---|---|---|---|---|
| `feature/topic-info` | `61d1d89` | 2026-12-28 | 补填题目名称并保留抽题编号与难度占位 | 本地合并入 `main` 与 `dev` |
| `feature/topic-code` | `590d149` | 2026-12-28 | 补填题目编号 `AX.17B` 与题目给定范围 | 本地合并入 `main` 与 `dev` |
| `feature/topic-difficulty` | `cd99adf` | 2026-12-28 | 填定题目难度为综合并补齐必备与扩展功能说明 | 本地合并入 `main` 与 `dev` |
| `feature/unify-repo-url` | `52e3011` | 2026-12-28 | 统一部署说明与 README 中的仓库地址 | 本地合并入 `main` 与 `dev` |
| `feature/remove-partner-section` | `64a1829` | 2026-12-28 | 移除配对部署验证内容，按课程设计交付规范组织 | 本地合并入 `main` 与 `dev` |
| `feature/align-course-design` | `65ba7cb` | 2026-12-28 | 统一 Maven 坐标与仓库名，清理实验编号注释并参数化地址 | 本地合并入 `main` 与 `dev` |
| `fix/health-check-after-auth` | `1e40cb4` | 2026-12-29 | 健康检查适配全站登录校验，`verify.sh` 增加 401 断言 | 本地合并入 `main` 与 `dev` |
| `feature/test-data-alignment` | `9d815a1` | 2026-12-29 | 补齐 `reset-data.sql` 全状态测试数据并对齐数据库文档 | 本地合并入 `main` 与 `dev` |
| `docs/test-report-20261229` | `d6c4e7b` | 2026-12-29 | 回填虚拟机真实测试结果与缺陷回归记录 | 本地合并入 `main` 与 `dev` |
| `docs/ui-regression-20261229` | `6473c88` | 2026-12-29 | 补齐 BUG-01/02 浏览器 UI 回归，缺陷回归率 100% | 本地合并入 `main` 与 `dev` |

## 5. 本批补建 PR 清单

| PR | 分支 | 标题 | 改动摘要（分支提交） | 合并提交 | 状态 |
|---|---|---|---|---|---|
| [#1](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/1) | `docs/pr-review-record` | docs(process): 新增 Pull Request 评审记录与工作流说明 | 新增本文件，记录 PR 流程、检查清单与既有分支合并历史（`33041ae`） | `45396e7` | 已合并 |
| [#2](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/2) | `docs/defense-checklist` | docs(defense): 新增答辩前彩排与应急检查清单 | 新增 `docs/答辩/答辩前检查清单.md`：答辩前分时检查项、控时检查表、应急与彩排记录（`0924307`） | `63bacbe` | 已合并 |
| [#3](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/3) | `docs/ai-log-42` | docs(log): 记录第 42 条 AI 协作留痕并同步条数 | 追加 `AI_LOG.md` 第 42 条，同步总结报告/AI 使用说明/演示脚本/PPT 条数 41→42（`abb9674`） | `9a8bd01` | 已合并 |
| [#4](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/4) | `docs/doc-index-sync` | docs(process): 同步文档索引与交付物表中的新增过程材料 | README、总结报告过程回顾与附录 A、演示脚本补充新增文档入口（`861a53b`） | `0f91bf1` | 已合并 |
| [#5](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/5) | `docs/pr-record-fill` | docs(process): 回填 PR 评审记录与遗留事项状态 | 回填本表与各处 PR 状态：总结报告不足表/附录 C、台账 O-06、中期检查 P-07 与遗留、架构评审遗留风险（`452af04`） | `bbb7bde` | 已合并 |
| [#6](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/6) | `docs/platform-replies` | docs(defense): 新增平台评语回复稿与版本更新提醒说明 | 新增 `docs/答辩/平台回复稿.md`：版本更新文案、第 3 轮 11 条逐条回复与证据速查；追加 `AI_LOG.md` 第 43 条并同步条数 42→43（分支提交见本 PR） | `818df66` | 已合并 |
| [#7](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/7) | `docs/rehearsal-record` | docs(defense): 归档计时彩排记录并修正库存期望与数据重置提示 | 新增 `docs/答辩/彩排记录-20261230.md` 与 8 张彩排截图；更新检查清单第 2/4/6 节、演示脚本库存与重置说明；追加 `AI_LOG.md` 第 44 条并同步条数 43→44（分支提交见本 PR） | 随本 PR 合并生成（`git log --merges` 可查） | 随本 PR 合并关闭 |
| [#8](https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue/pull/8) | `test/order-service-unit-tests` | test(order): 补充 OrderServiceImpl 核心路径单元测试与用例编号 | 新增 `OrderServiceImplTest` 19 个 Mockito 单测（优惠码/预扣重建/回滚/状态流转/越权/分页）；`测试用例集.md` 新增 TC-O10（优惠码 `SHIYI50`）、TC-O11（五级地区联动）；同步测试报告、README、工程总结报告、台账、答辩材料与 PPT 为 36/36 用例、69 个单测、行覆盖 76.7%（`OrderServiceImpl` 100%）；追加 `AI_LOG.md` 第 45 条并同步条数 44→45（分支提交见本 PR） | 随本 PR 合并生成（`git log --merges` 可查） | 随本 PR 合并关闭 |

## 6. 遗留说明

- 既有 10 个功能/修复/文档分支已提前合入 `main`，属于本地合并历史，无法补发 GitHub PR；本批 8 个 PR 为真实增量改动，不代表对既有分支的追溯性评审。
- 剩余分支覆盖率 11.0%（`OrderServiceImpl` 行覆盖 100%、分支 98.1% 已由 `OrderServiceImplTest` 覆盖）、10 倍并发压测复跑、R-01/R-02/R-04 风险项仍为已知未关闭事项，登记见 `docs/过程/评语整改台账.md` 第 6 节与 `docs/工程总结报告.md` 第 8 节；虚拟机 13 类 69 例已于 2026-12-30 全量复跑通过（行覆盖 84.7%）。
- 本记录由本人自查整理，教师复核意见以课程平台评语为准。
