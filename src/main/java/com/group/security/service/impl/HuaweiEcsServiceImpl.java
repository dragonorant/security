package com.group.security.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.alibaba.fastjson2.JSONObject;
import com.group.security.cache.Cache;
import com.group.security.config.EcsProperties;
import com.group.security.exception.EcsException;
import com.group.security.factory.EcsFactory;
import com.group.security.service.EcsService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class HuaweiEcsServiceImpl implements EcsService {
    @Autowired
    private EcsProperties ecsProperties;

    /**
     * <a href="https://support.huaweicloud.com/api-vpc/vpc_apiv3_0025.html">...</a>
     */
    @Override
    public void authorizeSecurityGroup(List<String> ips, int policy)
    {
        List<EcsProperties.HuaweiEcs> huaweiEcsList = ecsProperties.getHuaweiEcs();
        if (CollectionUtil.isEmpty(huaweiEcsList)){
            return;
        }
        registerToken();

        List<? extends HuaweiEcs> huaweiGroupList
                = ips
                .stream()
                .map(ip -> huaweiEcsList
                        .stream()
                        .map(huaweiEcs -> {
                            Map<String, List<EcsProperties.HuaweiEcs.HuaweiGroupIp>> targetGroup =
                                    huaweiEcs.getTargetGroup();
                            if (CollectionUtil.isEmpty(targetGroup)) {
                                throw new EcsException("huawei target group cannot empty");
                            }
                            List<EcsProperties.HuaweiEcs.HuaweiGroupIp> huaweiGroupIpList = policy > 0 ? targetGroup.get("white") :
                                    targetGroup.get("black");
                            return huaweiGroupIpList.stream().map(huaweiGroupIp -> {
                                        List<String> groupIdList = huaweiGroupIp.getGroupIdList();
                                        EcsProperties.HuaweiEcs.HuaweiAddressGroup addressGroup = huaweiGroupIp.getAddressGroup();
                                        if (CollectionUtil.isEmpty(groupIdList) && ObjectUtil.isEmpty(addressGroup)) {
                                            throw new EcsException("huawei security group id and ip address group cannot be empty at the same time");
                                        }
                                        if (CollectionUtil.isNotEmpty(groupIdList) && ObjectUtil.isNotEmpty(addressGroup)) {
                                            throw new EcsException("huawei security group id and ip address group cannot exist at the same time");
                                        }
                                        String domainName = huaweiEcs.getDomainName();
                                        String userName = huaweiEcs.getUserName();
                                        String cacheKey = domainName + ":" + userName;
                                        Cache<String, HuaweiToken> cache = Cache.getInstance();
                                        HuaweiToken huaweiToken = cache.get(cacheKey);
                                        assert huaweiToken != null;

                                        if (CollectionUtil.isNotEmpty(groupIdList)) {
                                            return groupIdList.stream().map(groupId -> {
                                                HuaweiEcsGroup huaweiEcsGroup = new HuaweiEcsGroup();
                                                huaweiEcsGroup.setRegion(huaweiEcs.getRegion());
                                                huaweiEcsGroup.setProjectId(huaweiEcs.getProjectId());
                                                huaweiEcsGroup.setToken(huaweiToken.getToken());
                                                huaweiEcsGroup.setType("group");

                                                huaweiEcsGroup.setSecurityGroupId(groupId);
                                                huaweiEcsGroup.setDirection("ingress");
                                                huaweiEcsGroup.setEthertype("IPv4");
                                                // 为空代表支持所有协议
//                                        huaweiEcsGroup.setProtocol("");
                                                // 功能说明：端口取值范围
                                                // 取值范围：支持单端口(80)，连续端口(1-30)以及不连续端口(22,3389,80)
                                                // 约束：端口值的范围1~65535, 不管黑白, 全端口开放
//                                                huaweiEcsGroup.setMultiport("1-65535");
                                                huaweiEcsGroup.setAction(policy > 0 ? ActionEnum.ALLOW : ActionEnum.DENY);
                                                huaweiEcsGroup.setRemoteIpPrefix(ip);
                                                return huaweiEcsGroup;
                                            }).toList();
                                        }
                                        if (ObjectUtil.isNotEmpty(addressGroup)) {
                                            String securityGroupId = addressGroup.getGroup();
                                            List<String> addressGroupList = addressGroup.getAddressGroupList();
                                            if (CollectionUtil.isNotEmpty(addressGroupList)) {
                                                return addressGroupList.stream().map(address -> {
                                                    HuaweiEcsAddressGroup huaweiEcsAddressGroup = new HuaweiEcsAddressGroup();
                                                    huaweiEcsAddressGroup.setRegion(huaweiEcs.getRegion());
                                                    huaweiEcsAddressGroup.setProjectId(huaweiEcs.getProjectId());
                                                    huaweiEcsAddressGroup.setToken(huaweiToken.getToken());
                                                    huaweiEcsAddressGroup.setType("address");
                                                    // 所属 group Id
                                                    huaweiEcsAddressGroup.setSecurityGroupId(securityGroupId);
                                                    huaweiEcsAddressGroup.setAddressGroupId(address);
                                                    huaweiEcsAddressGroup.setIpSet(Set.of(ip));
                                                    return huaweiEcsAddressGroup;
                                                }).toList();
                                            }
                                            throw new EcsException("huawei address group list cannot empty");
                                        }
                                        throw new EcsException("huawei security group id and ip address group cannot be empty at the same time");
                                    })
                                    .toList()
                                    .stream()
                                    .flatMap(Collection::stream)
                                    .toList()
                                    ;
                        })
                        .toList()
                        .stream()
                        .flatMap(Collection::stream)
                        .toList())
                .toList()
                .stream()
                .flatMap(Collection::stream)
                .toList();
        authorizeSecurityGroup(huaweiGroupList);
    }

    // 创建 安全组规则 /v3/{project_id}/vpc/security-group-rules
    // 更新 ip地址组规则 /v3/{project_id}/vpc/address-groups/{address_group_id}
    private void authorizeSecurityGroup(List<? extends HuaweiEcs> huaweiGroupList) {
        if (CollectionUtil.isEmpty(huaweiGroupList)) {
            return;
        }
        Boolean enable = ecsProperties.getEnable();
        if (!enable) {
            return;
        }
        // 对应的 type
        for (HuaweiEcs huaweiEcs : huaweiGroupList) {
            String type = huaweiEcs.getType();
            switch (type) {
                case "group" -> authorizeSecurityGroup((HuaweiEcsGroup) huaweiEcs);
                case "address" -> authorizeSecurityGroup((HuaweiEcsAddressGroup) huaweiEcs);
                default -> throw new EcsException("huawei ecs group type is error");
            }
        }

    }

    public void authorizeSecurityGroup(HuaweiEcsGroup huaweiEcsGroup){
//        // 创建安全组规则 url
        String region = huaweiEcsGroup.getRegion();
        String url = "https://vpc.{region}.myhuaweicloud.com/v3/{project_id}/vpc/security-group-rules";
        String projectId = huaweiEcsGroup.getProjectId();
        // 需要替换 projectId
        url = url.replace("{region}", region)
                .replace("{project_id}", projectId);
        String body = "{\n" +
                "    \"security_group_rule\": {\n" +
                "        \"security_group_id\": \""+ huaweiEcsGroup.getSecurityGroupId() +"\", \n" +
                "        \"direction\": \""+ huaweiEcsGroup.getDirection() +"\", \n" +
                "        \"description\": \"security group rule description\", \n" +
                "        \"action\": \""+ huaweiEcsGroup.getAction().getCode() +"\", \n" +
                "        \"priority\": \""+ huaweiEcsGroup.getPriority() +"\", \n" +
                "        \"remote_ip_prefix\": \""+ huaweiEcsGroup.getRemoteIpPrefix() +"\"\n" +
                "    }\n" +
                "}";
        HttpRequest request = HttpRequest.post(url);
        request.body(body);
        HttpResponse response = setToken(request, huaweiEcsGroup.getToken());
        log.info("{}", response);
    }
    public void authorizeSecurityGroup(HuaweiEcsAddressGroup huaweiEcsGroup){
//        // 创建安全组规则 url
        String region = huaweiEcsGroup.getRegion();
        String url = "https://vpc.{region}.myhuaweicloud.com/v3/{project_id}/vpc/address-groups/{address_group_id}";
        String projectId = huaweiEcsGroup.getProjectId();
        // 需要替换 projectId
        url = url.replace("{region}", region)
                .replace("{project_id}", projectId)
                .replace("{address_group_id}",huaweiEcsGroup.getAddressGroupId())
        ;
        String body = "{\n" +
                "    \"address_group\": {\n" +
                "        \"ip_set\": " + JSONObject.toJSONString(huaweiEcsGroup.getIpSet()) + "\n" +
                "    }\n" +
                "}";
        HttpRequest request = HttpRequest.put(url);
        request.body(body);

        HttpResponse response =
                setToken(request, huaweiEcsGroup.getToken());
        log.info("{}", response);
    }

    private HttpResponse setToken(HttpRequest request, String token) {
        request.header("X-Auth-Token", token);
        request.header("User-Agent", "API Explorer");
        request.header("Content-Type", "application/json");
        return request.execute();

    }
    @Override
    public void afterPropertiesSet() {
        EcsFactory.register("HUAWEI-ECS", this);
    }

    public void registerToken(){
        List<EcsProperties.HuaweiEcs> huaweiEcs = ecsProperties.getHuaweiEcs();
        if (CollectionUtil.isEmpty(huaweiEcs)){
            throw new EcsException("huawei ecs list is empty");
        }
        huaweiEcs.forEach(HuaweiEcsServiceImpl::accept);
    }

    private static void accept(EcsProperties.HuaweiEcs ecs)
    {
        String domainName = ecs.getDomainName();
        String userName = ecs.getUserName();
        String cacheKey = domainName + ":" + userName;
        Cache<String, HuaweiToken> cache = Cache.getInstance();
        HuaweiToken huaweiToken = cache.get(cacheKey);
        if (null != huaweiToken){
            return;
        }
        String region = ecs.getRegion();
        String url = "https://iam.{region}.myhuaweicloud.com/v3/auth/tokens";
        HttpRequest request =
                HttpRequest.post(url.replace("{region}", region));
        String body = "{\n" +
                " \"auth\": {\n" +
                "  \"identity\": {\n" +
                "   \"methods\": [\n" +
                "    \"password\"\n" +
                "   ],\n" +
                "   \"password\": {\n" +
                "    \"user\": {\n" +
                "     \"domain\": {\n" +
                "      \"name\": \"" + domainName + "\"\n" +
                "     },\n" +
                "     \"name\": \""+ userName +"\",\n" +
                "     \"password\": \"" + ecs.getPassword() + "\"\n" +
                "    }\n" +
                "   }\n" +
                "  },\n" +
                "  \"scope\": {\n" +
                "   \"project\": {\n" +
                "    \"id\": \"" + ecs.getProjectId() + "\"\n" +
                "   }\n" +
                "  }\n" +
                " }\n" +
                "}";
        request.body(body);
        request.header("Content-Type", "application/json;charset=UTF-8");
        request.header("User-Agent", "PI Explorer");

        HttpResponse response = request.execute();
        log.info("response {}", response);
        // 说明获取成功
        if (201 == response.getStatus()){
            JSONObject responseBody = JSONObject.parse(response.body());
            log.info("responseBody : {}", JSONObject.toJSONString(responseBody));
            // 到期时间
            String expiresAt = responseBody.getJSONObject("token").getString("expires_at");
            log.info("expiresAt : {}", expiresAt);
            // 获取到的 token
            String token = response.header("X-Subject-Token");
            if (null != expiresAt && null != token){
                huaweiToken = new HuaweiToken(token, expiresAt);
                cache.put(cacheKey, huaweiToken, expiresAt);
                // 塞入缓存中
                return;
            }
        }
        throw new EcsException("huawei token is empty");
    }


    @Data
    @AllArgsConstructor
    public static class HuaweiToken implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /**
         * 对应的 token 值
         */
        private String token;

        /**
         * 过期时间
         */
        private String expiresAt;
    }

}
@Data
class HuaweiEcs {
    private String projectId;

    private String token;
    /**
     * 功能说明：安全组规则所属的安全组ID
     */
    private String securityGroupId;
    /**
     * 地区
     */
    private String region;
    /**
     * 需要强转的类型 --> group -> HuaweiEcsGroup
     *                 address -> HuaweiEcsAddressGroup
     */
    private String type;
}

/**
 * 懒得建枚举了
 */
@EqualsAndHashCode(callSuper = true)
@Data
class HuaweiEcsGroup extends HuaweiEcs {
    /**
     * 取值范围：
     * ingress 表示入方向
     * egress 表示出方向
     */
    private String direction = "ingress";
    /**
     * 取值范围：icmp、tcp、udp、icmpv6或IP协议号
     * <p>
     * 约束：
     * 为空表示支持所有协议
     * 协议为icmpv6时，网络类型应该为IPv6
     * 协议为icmp时，网络类型应该为IPv4
     */
    private String protocol;
    /**
     * 默认 ipv4
     * IPv4，IPv6
     */
    private String ethertype = "IPv4";
    /**
     * 功能说明：安全组规则生效策略
     * 取值范围：
     * allow表示允许
     * deny表示拒绝
     * 约束：默认值为deny
     */
    private ActionEnum action;
    /**
     * 功能说明：优先级
     * 取值范围：1~100，1代表最高优先级
     */
    private Integer priority = 1;
    /**
     * 功能说明：端口取值范围
     * 取值范围：支持单端口(80)，连续端口(1-30)以及不连续端口(22,3389,80)
     * 约束：端口值的范围1~65535
     * 当 protocol 与 multiport 均为空时, 代表全部放开, 与华为api 文档说的完全不一样
     */
    private String multiport;
    /**
     * 功能说明：远端IP地址，当direction是egress时为虚拟机访问端的地址，当direction是ingress时为访问虚拟机的地址
     * 取值范围：IP地址，或者cidr格式
     * 约束：与remote_group_id、remote_address_group_id互斥
     */
    private String remoteIpPrefix;


}

@Data
@EqualsAndHashCode(callSuper = true)
class HuaweiEcsAddressGroup extends HuaweiEcs{

    private String addressGroupId;
    /**
     * ip 地址
     */
    private Set<String> ipSet;
}

/**
 * 此处应当为单例
 */


@Getter
@AllArgsConstructor
enum ActionEnum{
    ALLOW("allow", "表示允许"),
    DENY("deny", "表示拒绝"),
    ;
    private final String code;
    private final String desc;

}

