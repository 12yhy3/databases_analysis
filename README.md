# 菜谱数据分析系统

这是一个基于 Spring Boot 的 RESTful JSON 数据分析小项目。项目使用 MySQL 保存菜谱数据，并提供接口分析菜谱数量、菜系分布、热门食材和食材数量分布。

## 项目定位

本项目不做机器学习模型训练，也不做菜系预测。当前数据集虽然原始文件分为 `train.json` 和 `test.json`，但在本项目中只把它们看作两个数据来源：

- `train`：带有菜系标签的菜谱数据，适合做主要统计分析。
- `test`：不带菜系标签的菜谱数据，可以用于分析食材结构。

## 技术栈

- Java 17
- Spring Boot
- Spring Web
- Spring JDBC
- MySQL
- Jackson

## 目录结构

```text
controller  接收 RESTful 请求
service     组织业务逻辑
repository  访问 MySQL 数据库
entity      数据库实体对象
dto         接口返回对象
exception   统一异常处理
utils       数据集导入工具
```

## 数据库

建表 SQL：

```text
sql/schema.sql
```

主要表：

```text
dataset_source      数据来源
recipe              菜谱记录
ingredient          食材字典
recipe_ingredient   菜谱和食材关联
```

默认数据库连接配置在：

```text
src/main/resources/application.properties
```

默认配置：

```text
数据库：dataset_analysis
用户名：root
密码：root
端口：3306
```

## 启动项目

```bash
mvn spring-boot:run
```

启动后访问：

```text
http://localhost:8080
```

## 已实现接口

### 健康检查

```http
GET /api/health
```

### 查询数据来源

```http
GET /api/datasets
```

### 查询数据来源详情

```http
GET /api/datasets/{id}
```

### 查询分析摘要

```http
GET /api/datasets/{id}/analysis/summary
```

返回内容包括：

- 菜谱总数
- 菜系数量
- 食材数量
- 平均食材数
- 最少食材数
- 最多食材数

### 查询菜系分布

```http
GET /api/datasets/{id}/analysis/cuisines?limit=10
```

### 查询热门食材

```http
GET /api/datasets/{id}/analysis/ingredients?limit=10
```

### 查询食材数量分布

```http
GET /api/datasets/{id}/analysis/ingredient-counts
```

### 查询菜谱详情

```http
GET /api/recipes/{id}
```

## 你自己可以继续实现的分析功能

下面这些功能已经适合你自己写，既能体现个人理解，又不会破坏当前最小版本。

### 1. 每个菜系的平均食材数量

目标：统计每种菜系的平均食材数，判断哪些菜系用料更复杂。

建议接口：

```http
GET /api/datasets/{id}/analysis/cuisine-ingredient-avg
```

提示 SQL 思路：

```sql
SELECT cuisine, AVG(ingredient_count)
FROM recipe
WHERE source_id = ? AND cuisine IS NOT NULL
GROUP BY cuisine
ORDER BY AVG(ingredient_count) DESC;
```

### 2. 指定菜系的热门食材

目标：输入一个菜系，例如 `italian`，统计这个菜系最常出现的食材。

建议接口：

```http
GET /api/datasets/{id}/analysis/cuisines/{cuisine}/ingredients?limit=10
```

提示：需要在 `recipe`、`recipe_ingredient`、`ingredient` 三张表之间做 JOIN。

### 3. 食材共现分析

目标：统计哪些食材经常一起出现在同一道菜里，例如 `salt + olive oil`。

建议接口：

```http
GET /api/datasets/{id}/analysis/ingredient-pairs?limit=10
```

提示：可以对 `recipe_ingredient` 表做自连接，同一道菜中两个不同食材组成一对。

## 测试

```bash
mvn test
```

