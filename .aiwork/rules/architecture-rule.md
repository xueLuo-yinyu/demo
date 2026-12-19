# 通用架构设计规约

## 基础规范引用

- **核心准则**：本工程遵循《阿里巴巴 Java 开发手册（泰山版）》中的所有**【强制】**条款。
- **冲突处理（优先级）**：当《阿里巴巴 Java 开发手册》与本规约（`architecture-rule.md`）发生冲突时，**必须以本规约为主**；当项目存量代码结构和规则与本规约发生冲突时，**必须以项目存量代码结构和规则为主**。

# 架构设计和代码约束

## 1. 可读性优先

- 代码被阅读的次数远多于被撰写的次数
- 使用清晰的变量和方法命名
- 优先使用自解释的代码而非注解
- 保持一致的格式

## 2. KISS（保持简单）

- 使用最简单的解决方案
- 避免过度设计
- 不做过早优化
- 易于理解 > 聪明的代码

## 3. DRY（不重复自己）

- 将共用逻辑提取为方法
- 建立可复用的组件
- 在模块间共享工具方法
- 避免复制粘贴代码

## 4. YAGNI（你不会需要它）

- 在需要之前不要新建功能
- 避免推测性的通用化
- 只在需要时增加复杂度
- 从简单开始，需要时再重构

## 5. SOLID

- **S (单一职责)**：每个类/方法仅负责一项核心任务，严禁职责耦合
- **O (开闭原则)**：通过抽象和多态应对变化，禁止修改已上线的稳定代码
- **L (里氏替换)**：子类必须透明地替换父类，确保继承链的行为一致性
- **I (接口隔离)**：接口设计需精简，禁止强迫实现无关方法
- **D (依赖倒置)**：面向接口编程，高层不依赖底层实现细节，统一由 IOC 容器管理


# 技术栈约束

## 依赖的框架、中间件和版本说明

优先使用xxx-dependencie中的二/三方依赖与版本，避免自己定义版本

```xml
<parent>
	<groupId>com.xxx.framework</groupId>
	<artifactId>xxx-dependencies</artifactId>
	<version>3.2.3</version>
</parent>
```

# 架构约束

## 工程名词定义

### 工程、模块、包、应用、系统的定义

| 名词 | 定义 |
| ---- | --- |
| 工程（Project） | 对应git project/idea project，git clone的地址，备注：Project也可译成项目，不过与业务立项的项目在命名上有冲突，所以译成工程 |
| 模块（Module） | 一个工程中可以包含多个模块，模块可以生成独立的jar包，模块与模块间需要通过maven依赖 |
| 包（Package） | 一个模块中可以包含多个包，用于对类、接口等做分组、分类管理 |
| 应用（Application） | 可部署的单元，对应鲁班上的应用 |

### 工程分类

- app类工程，提供对客Rest接口和实现的工程
- server类工程，提供Rpc接口和实现的工程
- admin类工程，提供后台管理Rest接口和实现的工程

## 工程分模块

### 工程拆分为api、web、service模块

- 说明：

```
[xxx-app/server/admin]                     （业务工程名）
  ├─ xxx-web                               （server类工程可以不包含此模块， app或admin类工程此模块为应用启动模块）
  ├─ xxx-service                           （server类工程此模块为启动模块，app或admin类工程此模块可选，根据业务负责程度拆包，暴露rpc实现）
  ├─ xxx-api                               （api模块，RPC 接口定义）
```

## 模块分包

### api模块第一层包分成3类：exception、util、多个业务模块包

说明：

```
com.xxx.xxx.api
  ├─ util                                     （对外提供的基础工具类，命名规范：名词 + Util）
  └─ [Business module]                        （按业务模块分多个包）
         ├─ facade                            （此包下放某个业务模块对外提供的服务的接口定义，命名规范：IXxxFacade）
         ├─ dto                               （所有的传输层对象，且 DTO 对象的字段类型统一使用包装类型，命名规范：XxxDTO）
         └─ request                           （API 接口的请求入参类，入参对象内部可以包含 DTO，命名规范：XxxRequest）

```

### web/service模块按照业务模块分第一层包，在业务模块包内部按照技术模块分包

说明：

```
com.xxx.xx
  ├─common                                      （多个业务模块共用）
  │  ├─ constant                                （常量类和枚举类型）
  │  ├─ exception                               （内部自定义抛出的异常类）
  │  └─ util                                    （应用内部定义的工具类）
  └─ [Business module]                          （业务模块，一个业务系统会有多个业务模块）
     ├─ config                                  （所有的配置类。命名规范：名词 + Config）
     ├─ controller                              （某个业务域对外提供的所有 REST 类，命名规范：XxxController）
     │  ├─ converter                            （所有的 REST 方法的 request 对象、页面模型与 model 模型的转换类）
     │  ├─ request                              （REST 方法的请求参数，命名规范：XxxRequest）
     ├─ page                                    （面向客户端的页面对象，页面对象里面包含组件对象与表单类对象）
     ├─ component                               （页面内的展示类组件对象，命名规范：XxxComponent）
     ├─ field                                   （页面内的表单类组件对象，命名规范：XxxField）
     ├─ rpc                                     （对外提供 RPC 接口的实现类，主要做参数校验，返回值处理等，无业务逻辑，里面直接调用 service）
     ├─ job                                     （JOB 入口的 Handler，主要做参数校验，返回值处理等，无业务逻辑，命名规范：XxxJobHandler）
     ├─ mq                                      （MQ 的 Listener，主要做参数校验，返回值处理等，无业务逻辑，业务逻辑写在 service 里）
     ├─ model                                   （应用内部定义的数据模型）
     │  └─ converter                            （应用内部定义的数据模型与其他模型的转换）
     ├─ service                                 （同一个业务模块下面所有 service 接口定义，用来实现具体的业务逻辑）
     │  └─ impl                                 （所有的 service 的接口实现类）
     ├─ repo                                    （所有 repo 层的接口定义，用于对外部服务请求进行封装与防腐处理）
     │  ├─ impl                                 （repo 层的接口的实现）
     │  ├─ request                              （repo 接口的请求入参对象（非必选，repo 接口的入参也可以是 model 对象））
     └─ dao                                     （所有持久化数据接口的定义。对 dao 层的调用需要经过 repo 层的封装，不可以由 service 直接调用 dao 层）
        ├─ entity                               （数据库持久层对象，命名：XxxxEntity）
        ├─ mapper                               （所有数据库 DAO 层接口的定义，命名规范：XxxMapper；一个 DAO 接口的定义对应一张表或者一组相关的表）
        └─ xxx                                  （xxx 表示不同的存储介质，比如 Elasticsearch、HBase、Cache；此包下放置与这些存储交互的工具实现类）
```
分包的模块与实际包含的类/接口类型保持一致   

- 通用分层依赖关系：controller/rpc/mq/job -> service -> repo -> dao
- 严禁低层依赖高层，例如：dao -> repo, repo -> service

## REST层设计/编码约束

### 总则

- REST层只处理参数校验/流量控制/版本路由等通用逻辑
- REST层禁止编写业务逻辑

### REST模型命名

- API返回值需要使用com.xxx.commons.api.Result统一封装
- 如果返回值需要分页，使用com.xxx.commons.api.PageView统一封装

| 模型分层 | 模型命名 |
| ------- | ------ |
| REST 请求 | xxxRequest |
| REST 响应 | xxxResponse |

#### 示例

```java

// 分页
@PostMapping("/xxx")
public Result<PageView<XxxResponse>> getXxxList(XxxRequest request);

// 非分页
@PostMapping("/xxx/{id}")
public Result<XxxResponse> getXxxById(@PathVariable("id") Long id);

```

```json
//成功
{
    "code": 10000,
    "success": true,
    "msg": "success",
    "data": {
        "total": 100,
        "page" : 1,
        "size" : 10,
        "pages" :10,
        "list": [
            {
                "id": 1,
                "name": "client1"
            },
            {
                "id": 2,
                "name": "client2"
            }
        ]
    }
}

//失败
{
    "code": -1,
    "success": false,
    "msg": "系统异常",
    "data": null
}
```

二方包地址如下：

```xml
<groupId>com.xxx.commons</groupId>
<artifactId>commons-api</artifactId>
<version>2.1.0</version>
```
### REST层异常处理

REST层不处理异常，交由SpringMVC的统一异常处理类处理

```java
@ControllerAdvice
public class GlobalExceptionHandler {
    
    @ResponseBody
    @ExceptionHandler({Exception.class, Throwable.class}) 
    public Result<?> handleException(Exception e) {
        log.error("REST层异常", e);
        return Result.failed(e.getMessage());
    }
}
```

## RPC层设计/编码约束

### 总则

- RPC层只处理参数校验/流量控制/版本路由等通用逻辑
- RPC层禁止编写业务逻辑

### 分层模型命名

- API返回值需要使用com.xxx.commons.api.Result统一封装
- 如果返回值需要分页，使用com.xxx.commons.api.PageView统一封装

| 模型分层 | 模型命名 |
| ------- | ------ |
| RPC 请求 | xxxRequest |
| RPC 响应 | xxxDTO |

#### 示例

```java

public interface UserFacade {
    /**
     * 根据条件查询用户
     */
    Result<UserDTO> findByCondition(@Valid xxxRequest request);
}

public class UserFacadeImpl implements UserFacade {
    /**
     * 根据条件查询用户
     */
    @Override
    public Result<UserDTO> findByCondition(@Valid xxxRequest request) {
        return Result.success(Convert2DTO(userService.find(convert2BO(request))));
    }
}

```

### RPC层异常处理

- RPC层不处理异常，交由RPC拦截器统一处理

正例
```java
public class UserFacadeImpl implements UserFacade {
    
    @Override
    public Result<UserDTO> execute(UserRequest request) {
        //执行业务逻辑
        userService.doService(request);
        return Result.success(xxx);
    }
}


```

正例
```java
public class UserFacadeImpl implements UserFacade {
    
    @Override
    public Result<UserDTO> execute(UserRequest request) {
        //执行业务逻辑
        userService.doService(request);
        return Result.success(xxx);
    }
}

// 拦截器
public class LogRPCProviderInterceptor implements RPCProviderInterceptor {
    
    @Override
    public Object afterThrowing(RPCProviderContext context, Throwable t) {
        
        // 根据异常类型，返回异常
        if (t instanceof xxxBusinessException) {
            return Result.failed(t.getErrorCode(), t.getErrorMessage());
        }
        return Result.failed("9999", "系统异常，稍后再试");
    }
}
```
反例
```java
public class UserFacadeImpl implements UserFacade {
    
    @Override
    public Result<UserDTO> execute(UserRequest request) {
        //执行业务逻辑
        try {
            userService.doService(request);
        } catch (Exception e) {
            return Result.failed("9999", "系统异常，稍后再试");
        }
        return Result.success(xxx);
    }
}
```


## Service层设计/编码约束

### 总则

- Service层主要处理流程编排，领域业务等
- Service禁止直接操作数据库，缓存等中间件，必须通过Repo层进行交互

### 分层模型命名

| 模型分层 | 模型命名 |
| ------- | ------ |
| Service 请求 | xxxBO |
| Service 响应 | xxxBO(非DDD架构)/xxxDO(DDD架构) |

### 示例

```java

public interface UserService {
    /**
     * 根据条件查询用户
     */
    UserDO findByCondition(@Valid UserBO userBO);
}

public class UserServiceImpl implements UserService {
    /**
     * 根据条件查询用户
     */
    @Override
    public UserDO findByCondition(@Valid XxxBO xxxBO) {
        return userRepository.findByCondition(xxxBO);
    }
}
```

## Repo层设计/编码约束

- Repo层主要封装数据访问层能力，以及二三方接口调用，属于防腐层

### 分层模型命名

| 模型分层 | 模型命名 |
| ------- | ------ |
| Repo 请求 | xxxDO(DDD架构)/xxxBO(非DDD架构) |
| Repo 响应 | xxxBO(非DDD架构)/xxxDO(DDD架构) |

### 示例

```java

public interface UserRepo {

    UserDO findById(Long id);

    boolean save(UserDO userDO);
}

public class UserRepoImpl implements UserRepo {

    @Override
    public UserDO findById(Long id) {
        return Converter.convert2DO(mapper.findById(id));
    }

    public boolean save(UserDO userDO) {
        return mapper.insert(userDO) > 0;
    }
}
```

## Dao层设计/编码约束

### 总则

- Dao层直接与数据库、缓存、消息队列等中间件交互
- 数据库SQL严禁使用select * ，必须指定字段

### 分层模型命名

| 模型分层 | 模型命名 |
| ------- | ------ |
| Dao 请求 | Entity/xxxCondition |
| Dao 响应 | xxxEntity |

### 示例

```java

public interface UserDao {

    UserEntity findById(Long id);

    boolean save(UserEntity userEntity);
}
```
mybatis 示例
```xml
<!-- 用于select查询公用抽取的列 -->
<sql id="columns">
    <![CDATA[
    id, name, age
    ]]>
</sql>

<select id="findById" resultMap="UserEntityMap">
    select <include refid="columns" /> from user where id = #{id}
</select>
```