# 费用报销审批系统

## 项目简介

当前系统为费用报销审批系统，用于规范员工费用报销的提交、审批和财务复核流程，替代人工纸质流转或零散沟通方式，让报销单据从提交、审核、复核到完成的全过程都能在线留痕、可追踪、可统计。

## 技术栈

- **后端**: SpringBoot 3.2.0 + JPA + H2 Database
- **前端**: Vue 3 + Element Plus + Vue Router + Axios
- **数据库**: H2（嵌入式文件数据库）
- **Excel导出**: Apache POI

## 核心流程

1. **员工端流程**:
   - 员工登录系统，创建报销单并保存为草稿
   - 上传发票附件（必须）
   - 填写费用类型、金额、发生日期、报销说明等信息
   - 提交报销单，系统自动检查预算
   - 查看审批进度，若被驳回可重新编辑后再次提交

2. **主管审批流程**:
   - 主管登录系统，查看待审批单据列表
   - 查看报销单详情、附件和历史记录
   - 系统检查预算使用情况，显示预算状态
   - 填写审批意见，选择通过或驳回
   - 通过后：如果预算充足，自动进入财务复核；如果预算超额，进入超额审批环节

3. **超额审批流程**:
   - 当报销单超出预算时，自动进入超额审批环节
   - 管理员登录系统，查看待超额审批单据列表
   - 查看报销单详情、超额金额和审批级别
   - 根据超额金额，需要对应级别的审批人审批（部门经理/财务总监/总经理）
   - 填写审批意见，选择通过或驳回
   - 通过后进入财务复核环节

4. **财务复核流程**:
   - 财务人员登录系统，查看待复核单据列表
   - 确认金额、附件和业务合规性
   - 填写复核意见，选择通过或驳回
   - 通过后单据进入完成状态，预算金额自动确认使用

5. **管理员流程**:
   - 管理员登录系统，查看所有报销单数据
   - 管理预算设置（新增、编辑、调整、删除）
   - 按条件筛选查询，查看金额统计和预算使用情况
   - 导出Excel报表

## 主要目录结构

```
expense-reimbursement/
├── backend/                          # 后端项目
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/expense/
│   │   │   │   ├── ExpenseReimbursementApplication.java
│   │   │   │   ├── controller/       # Controller层
│   │   │   │   │   ├── UserController.java
│   │   │   │   │   ├── ExpenseController.java
│   │   │   │   │   └── AttachmentController.java
│   │   │   │   ├── service/          # Service层
│   │   │   │   │   ├── ExpenseStateMachine.java  # 状态机核心类
│   │   │   │   │   ├── UserService.java
│   │   │   │   │   ├── ExpenseService.java
│   │   │   │   │   └── AttachmentService.java
│   │   │   │   ├── repository/       # Repository层
│   │   │   │   │   ├── UserRepository.java
│   │   │   │   │   ├── ExpenseRepository.java
│   │   │   │   │   ├── AttachmentRepository.java
│   │   │   │   │   └── ApprovalRecordRepository.java
│   │   │   │   ├── entity/           # 实体类
│   │   │   │   │   ├── User.java
│   │   │   │   │   ├── Expense.java
│   │   │   │   │   ├── Attachment.java
│   │   │   │   │   └── ApprovalRecord.java
│   │   │   │   ├── enums/            # 枚举类
│   │   │   │   │   ├── ExpenseStatus.java
│   │   │   │   │   └── ApprovalNode.java
│   │   │   │   ├── config/           # 配置类
│   │   │   │   │   └── ExpenseStateMachine.java
│   │   │   │   └── exception/        # 异常处理
│   │   │   │       └── GlobalExceptionHandler.java
│   │   │   └── resources/
│   │   │       ├── application.properties
│   │   │       ├── data/             # H2数据库文件目录
│   │   │       └── uploads/          # 附件上传目录
│   │   └── test/
│   └── pom.xml
├── frontend/                         # 前端项目
│   ├── src/
│   │   ├── main.js
│   │   ├── App.vue
│   │   ├── router/index.js
│   │   └── views/                    # 页面组件
│   │       ├── Login.vue
│   │       ├── Layout.vue
│   │       ├── ExpenseList.vue
│   │       ├── ExpenseEdit.vue
│   │       ├── ExpenseDetail.vue
│   │       ├── PendingApproval.vue
│   │       ├── PendingFinance.vue
│   │       ├── PendingSpecialApproval.vue
│   │       ├── BudgetList.vue
│   │       └── Statistics.vue
│   ├── public/
│   ├── package.json
│   └── vue.config.js
└── readme.md
```

## 关键代码模块

### 后端核心模块

1. **ExpenseStateMachine** (`backend/src/main/java/com/example/expense/config/ExpenseStateMachine.java`)
   - 状态机核心管理类，定义完整的状态流转矩阵
   - 8种状态枚举：DRAFT（草稿）、PENDING_APPROVAL（待主管审批）、MANAGER_APPROVED（主管已通过）、MANAGER_REJECTED（主管已驳回）、PENDING_FINANCE（待财务复核）、FINANCE_APPROVED（财务已通过）、FINANCE_REJECTED（财务已驳回）、COMPLETED（已完成）
   - 状态流转合法性校验，防止非法状态回流
   - 重复操作检测，防止同一节点被反复处理
   - 权限校验，确保只有授权角色才能执行对应操作

2. **ExpenseService** (`backend/src/main/java/com/example/expense/service/ExpenseService.java`)
   - 报销单的创建、编辑、提交、审批、复核等核心业务逻辑
   - **四层并发控制**：悲观锁 + 乐观锁 + 版本号校验 + 二次检查
   - 基于状态机的状态流转控制，确保流程顺序正确
   - 数据校验（金额、日期、附件等）
   - 统计查询和Excel导出功能
   - 事务管理，确保状态变更和审批记录原子性

3. **AttachmentService** (`backend/src/main/java/com/example/expense/service/AttachmentService.java`)
   - 附件上传、下载、删除管理
   - 附件与报销单状态绑定校验

4. **ExpenseController** (`backend/src/main/java/com/example/expense/controller/ExpenseController.java`)
   - 提供RESTful API接口
   - 所有写操作接收 `version` 参数用于并发控制
   - 捕获并发冲突异常，返回友好错误信息
   - 处理前端请求，返回响应数据

5. **GlobalExceptionHandler** (`backend/src/main/java/com/example/expense/exception/GlobalExceptionHandler.java`)
   - 全局异常处理器
   - 统一处理 `OptimisticLockingFailureException` 和 `PessimisticLockingFailureException`
   - 返回标准错误码 `CONCURRENCY_CONFLICT`

6. **Expense 实体** (`backend/src/main/java/com/example/expense/entity/Expense.java`)
   - 采用单一 `status` 字段统一管理单据状态
   - 新增 `@Version` 字段实现乐观锁
   - 新增 `submitCount` 字段记录提交次数，用于版本隔离
   - 替代原有的双状态字段（approvalStatus/financeStatus）
   - 提供 transient 辅助方法用于状态判断

7. **ApprovalRecord 实体** (`backend/src/main/java/com/example/expense/entity/ApprovalRecord.java`)
   - 新增 `version` 字段标识审批记录所属的提交版本
   - 支持按提交版本分组查询，避免历史链路污染

### 审批链路版本管理机制

为解决"驳回后重新提交污染历史审批链路"问题，系统实现了完整的版本隔离机制：

**版本隔离核心设计：**
- 每次驳回后重新提交，生成新的提交版本（version）
- 所有审批记录都绑定到对应的提交版本
- 同一版本内检查节点是否已处理，不同版本互不干扰
- 详情页按版本分组展示审批历史，清晰区分每次提交的审批链路

**关键数据字段：**
- `Expense.submitCount`: 记录当前是第几次提交，每次重新提交时+1
- `ApprovalRecord.version`: 标识该审批记录属于哪次提交
- 新的审批记录 `action` 字段会区分"提交"和"重新提交"

**版本化重复操作检查：**
```
hasNodeBeenProcessedForVersion(expenseId, version, nodeCode)
```
仅检查当前版本内节点是否已处理，历史版本不影响新提交。

**版本化查询接口：**
- `GET /api/expense/{id}/records/grouped` - 按提交版本分组返回审批记录
- 每个版本组包含：版本号、提交时间、该版本下的所有审批记录

**前端展示效果：**
- 审批流程时间线按"第 N 次提交"分组显示
- 不同提交版本之间用分隔线隔开
- 每个版本内有独立的时间线，清晰展示当次审批进度

### 前端核心模块

1. **路由配置** (`frontend/src/router/index.js`)
   - 页面路由配置
   - 登录权限校验

2. **Layout组件** (`frontend/src/views/Layout.vue`)
   - 系统主布局
   - 根据角色显示不同的菜单入口

3. **业务页面**
   - `ExpenseList.vue`: 报销单列表页，支持搜索、筛选、统计、导出
   - `ExpenseEdit.vue`: 报销单编辑页，支持保存草稿、上传附件、提交
   - `ExpenseDetail.vue`: 报销单详情页，展示完整流程和审批记录
   - `PendingApproval.vue`: 主管待审批列表
   - `PendingFinance.vue`: 财务待复核列表
   - `Statistics.vue`: 管理员统计查询页

## 后端启动命令

```bash
cd backend
mvn spring-boot:run
```

或先打包再运行：

```bash
cd backend
mvn clean package
java -jar target/expense-reimbursement-0.0.1-SNAPSHOT.jar
```

## 前端启动命令

```bash
cd frontend
npm install
npm run serve
```

## 访问地址

- **前端页面**: http://localhost:8081
- **后端接口**: http://localhost:8080
- **H2控制台**: http://localhost:8080/h2-console

## H2控制台配置

- **JDBC URL**: `jdbc:h2:file:./src/main/resources/data/expensedb`
- **用户名**: `sa`
- **密码**: （空）

## 角色切换说明

系统预置了4个测试账号，通过不同账号登录来模拟不同角色：

| 用户名 | 密码 | 角色 | 说明 |
|--------|------|------|------|
| employee | 123456 | 员工 | 创建、编辑、提交报销单 |
| manager | 123456 | 主管 | 审批报销单 |
| finance | 123456 | 财务 | 复核报销单 |
| admin | 123456 | 管理员 | 查看全部数据、统计、导出 |

## 主要功能特性

### 报销单管理
- 新增、编辑草稿、提交、查看详情
- 列表查询、条件筛选、分页
- Excel导出（明细和汇总）
- 状态流转控制

### 审批流程
- 多级审批顺序约束（主管→财务）
- 审批意见和驳回原因记录
- 完整的审批链路追踪
- 防止重复审批、越级操作

### 附件管理
- 发票附件上传（提交前必须上传）
- 附件查看和下载
- 附件与单据状态绑定
- 格式和大小校验
- **附件状态一致性保证**：强事务 + 悲观锁 + 双重校验 + 自动修复四层机制
- **一致性管理接口**：校验、自动修复、详细报告

### 并发控制机制（四层防护）
为解决高并发场景下状态机重复流转问题，采用**悲观锁 + 乐观锁 + 版本号校验 + 二次检查**四层防护机制：

**第一层：悲观锁（数据库行锁）**
- 所有写操作使用 `SELECT ... FOR UPDATE` 锁定数据行
- 确保同一时间只有一个事务能修改同一单据
- 实现：`ExpenseRepository.findByIdWithLock()`

**第二层：乐观锁（版本号机制）**
- `Expense` 实体新增 `@Version` 注解的 `version` 字段
- JPA 自动管理版本号，每次更新版本号+1
- 版本号不匹配时抛出 `OptimisticLockingFailureException`

**第三层：版本号一致性校验**
- 前端请求时携带当前数据的 `version`
- 服务端 `validateConcurrency()` 方法比较前端版本与数据库版本
- 不一致时提前拒绝，避免无效处理

**第四层：获取锁后二次校验**
- 即使通过了前面的检查，在获取悲观锁后
- 再次检查审批记录，确保节点未被处理
- 双重保险，彻底杜绝重复操作

**异常处理：**
- 全局异常处理器 `GlobalExceptionHandler` 统一捕获并发异常
- 返回 `CONCURRENCY_CONFLICT` 错误码和友好提示
- 前端收到冲突错误后自动刷新数据，提示用户重试

### 附件状态一致性机制
为解决附件与报销单状态不一致问题，采用**强事务 + 悲观锁 + 双重校验 + 自动修复**四层保障机制：

**第一层：强事务保证原子性**
- 所有附件操作（上传、删除）使用 `@Transactional(rollbackFor = Exception.class)`
- 附件记录更新与 `hasAttachment` 字段更新在同一事务中
- 任何一步失败都会完整回滚

**第二层：悲观锁防并发**
- 附件操作前使用 `findExpenseWithLock()` 锁定报销单行
- 确保同一时间只有一个线程能修改附件和状态
- 避免"读-改-写"竞态条件

**第三层：双重状态校验**
- **操作前校验**：通过状态机 `canEdit()` 检查当前状态是否允许修改附件
- **操作后校验**：`updateHasAttachmentStatus()` 重新统计附件数量并更新 `hasAttachment`
- **状态机完整性校验**：`validateStateIntegrity()` 检查 `hasAttachment` 与实际附件数量是否一致
- **业务规则校验**：非草稿/已驳回状态的单据必须有附件

**第四层：一致性管理工具**
- **校验接口**：`GET /api/attachment/consistency/{expenseId}` 检查附件状态是否一致
- **修复接口**：`POST /api/attachment/consistency/fix/{expenseId}` 自动修复不一致问题
- **报告接口**：`GET /api/attachment/consistency/report/{expenseId}` 获取详细一致性报告

**关键修复点：**
1. 删除附件后重新统计剩余附件数量，正确更新 `hasAttachment` 状态
2. 删除草稿时使用 `deleteByExpenseIdWithLock()` 原子删除附件和更新状态
3. 所有写操作传递 `version` 参数，配合乐观锁防止并发冲突
4. 前端操作附件后刷新报销单数据，获取最新版本号和附件状态

**一致性校验触发时机：**
- 附件上传前/后
- 附件删除前/后
- 报销单提交前
- 状态机每次状态变更时
- 管理员可手动触发校验和修复

### 权限控制
- 员工只能看到自己的报销单
- 主管只能处理待审批单据
- 财务只能处理待复核单据
- 管理员可以查看所有数据
- 操作按钮根据角色和状态动态显示

### 数据统计
- 按条件筛选查询
- 金额汇总统计（总金额、待审批、已通过、已驳回、已完成）
- 单据数量统计
- 统计结果与明细、导出保持一致

## 数据库文件说明

H2数据库文件存储在 `backend/src/main/resources/data/` 目录下，支持追加数据存储，重启服务后数据不会丢失。

附件文件存储在 `backend/src/main/resources/uploads/` 目录下。
