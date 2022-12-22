使用配置中心是为了不泄漏机密信息, 比如 ecs 的key 与 secret, 账号密码等
针对不需要使用配置中心的可以去掉以下配置信息
```xml
        <!--注册中心客户端-->
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-discovery</artifactId>
            <version>2021.0.1.0</version>
        </dependency>
        <!--配置中心客户端-->
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-config</artifactId>
            <version>2021.0.1.0</version>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-bootstrap</artifactId>
            <version>3.1.2</version>
        </dependency>
```

主要用于定时操作云服务商安全组或者ip白名单等, 用于将本地动态ip 解析
```yaml
security:
  ecs:
    enable: true # 是否启用
    # 阿里相关配置
    aliEcs:
      - access-key-id: xxxx       # ali ak
        access-key-secret: xxx # ali sk
        region-id: xxx
        endpoint: xxx
        target-group: # 分为黑名单与白名单 black 与 white
          black: # 对应的 安全组id
            - xxx
          white:
            - xxx
    huaweiEcs:
      - project-id: xxxx #regison 对应的 projectId --> 实际未使用到
        region: xxxx # 地区,regison
        ak: xxxx # 
        sk: xxxxxx #
        user-name: xxxxxx # iam 账号名
        domain-name: xxxxx #主账号 帐号名
        password: xxxxxx #iam账号密码
        target-group: # 分为 白名单与黑名单 black 与 white
          black: # group-id-list 与 address-group 互斥
            - group-id-list: # 对应两种配置 group-id-list 直接设置到对应安全组中
              - xxxx # 对应的安全组id
            - address-group: # address-group 设置到安全组中的 ip 地址中
                group: xxxx # 在实际中未使用到, 可以在新增时, 填写。目前没有新建ip地址组的
                address-group-list:
                  - xxxx # 对应的ip地址组id

```