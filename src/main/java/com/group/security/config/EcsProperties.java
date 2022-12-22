package com.group.security.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 是否添加 黑名单 到对应的安全组
 */
@Data
@Slf4j
@Configuration
@Validated
@ConfigurationProperties(prefix = "security.ecs")
public class EcsProperties {

    private Boolean enable = false;
    @NotNull(value = "ali ecs is null")
    private List<AliEcs> aliEcs = new ArrayList<>();

    private List<AliDb> aliDbs = new ArrayList<>();

    @NotNull(value = "hua wer ecs is null")
    private List<HuaweiEcs> huaweiEcs = new ArrayList<>();

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Ali{
        @NotNull(value = "access key id is null")
        private String accessKeyId;

        @NotNull(value = "access key secret id is null")
        private String accessKeySecret;

        @NotNull(value = "endpoint is null")
        private String endpoint;

        @NotNull(value = "region id is null")
        private String regionId;
    }

    /**
     * 阿里相关的 cloud 配置
     */

    @Data
    @Validated
    @AllArgsConstructor
    @NoArgsConstructor
    @EqualsAndHashCode(callSuper = true)
    public static class AliEcs extends Ali {

        @NotNull(value = "target group id is null")
        private Map<String, List<String>> targetGroup;

    }

    @Data
    @Validated
    @AllArgsConstructor
    @NoArgsConstructor
    @EqualsAndHashCode(callSuper = true)
    public static class AliDb extends Ali {
        /**
         * rds id
         */
        @NotNull(value = "db id is null")
        private String dbId;
        /**
         * 白名单 名称
         */
        @NotNull(value = "white name is null")
        private String whiteName;
    }


    @Data
    @Validated
    @AllArgsConstructor
    @NoArgsConstructor
    public static class HuaweiEcs {
        @NotNull(value = "region is null")
        private String region;
        /**
         * iam 用户名
         */
        private String userName;
        /**
         * iam 密码
         */
        private String password;
        /**
         * 主账号name
         */
        private String domainName;

        private String projectId;
        /**
         * 华为 安全组 及其之下的 ip 地址组 信息
         */
        @NotNull(value = "target group id is null")
        private Map<String, List<HuaweiGroupIp>> targetGroup;

        @Data
        @Validated
        @AllArgsConstructor
        @NoArgsConstructor
        public static class HuaweiGroupIp{
            /**
             * 安全组id --> 针对 安全组添加 ip
             */
            private List<String> groupIdList;

            /**
             * 针对 地址组 添加 ip
             */
            private HuaweiAddressGroup addressGroup;
        }

        @Data
        @Validated
        @AllArgsConstructor
        @NoArgsConstructor
        public static class HuaweiAddressGroup {
            /**
             * 对应的安全组
             */
            private String group;
            /**
             * 对应的 ip 地址组id
             */
            private List<String> addressGroupList;
        }

    }

}
