package com.group.security.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.aliyun.auth.credentials.Credential;
import com.aliyun.auth.credentials.provider.StaticCredentialProvider;
import com.aliyun.sdk.service.ecs20140526.AsyncClient;
import com.aliyun.sdk.service.ecs20140526.models.AuthorizeSecurityGroupRequest;
import com.aliyun.sdk.service.ecs20140526.models.AuthorizeSecurityGroupResponse;
import com.aliyun.sdk.service.ecs20140526.models.AuthorizeSecurityGroupResponseBody;
import com.group.security.config.EcsProperties;
import com.group.security.factory.EcsFactory;
import com.group.security.service.EcsService;
import com.group.security.utils.IdUtils;
import darabonba.core.client.ClientOverrideConfiguration;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

@Slf4j
@Service
public class AliEcsServiceImpl implements EcsService {

    @Autowired
    EcsProperties ecsProperties;

    private void authorizeSecurityGroup(List<AliEcsGroup> groupList) {
        if (CollectionUtil.isEmpty(groupList)) {
            return;
        }
        List<EcsProperties.AliEcs> aliEcsList = ecsProperties.getAliEcs();
        aliEcsList.forEach(aliEcs -> {
            String accessKeyId  = aliEcs.getAccessKeyId();
            String accessKeySecret = aliEcs.getAccessKeySecret();
            // Configure Credentials authentication information, including ak, secret, token
            StaticCredentialProvider provider = StaticCredentialProvider.create(Credential.builder()
                    .accessKeyId(accessKeyId)
                    .accessKeySecret(accessKeySecret)
                    //.securityToken("<your-token>") // use STS token
                    .build());

            // Configure the Client

            AsyncClient client = AsyncClient.builder()
                    .region(aliEcs.getRegionId()) // Region ID
                    //.httpClient(httpClient) // Use the configured HttpClient, otherwise use the default HttpClient (Apache HttpClient)
                    .credentialsProvider(provider)
                    //.serviceConfiguration(Configuration.create()) // Service-level configuration
                    // Client-level configuration rewrite, can set Endpoint, Http request parameters, etc.
                    .overrideConfiguration(
                            ClientOverrideConfiguration.create()
                                    .setEndpointOverride(aliEcs.getEndpoint())
                            //.setConnectTimeout(Duration.ofSeconds(30))
                    )
                    .build();

            List<AuthorizeSecurityGroupRequest> authorizeSecurityGroupRequestList = groupList
                    .stream()
                    .map(ecsGroup -> {
                        List<String> groupIdList = ecsGroup.getGroupId();
                        return groupIdList.stream().map(groupId -> AuthorizeSecurityGroupRequest.builder()
                                .policy(ecsGroup.getPolicy().getCode())
                                .priority(ecsGroup.getPriority())
                                .ipProtocol(ecsGroup.getProtocol().getCode())
                                .sourceCidrIp(ecsGroup.getIp())
                                .portRange(ecsGroup.getPortRange())
                                .clientToken(IdUtils.nanoId())
                                .regionId(aliEcs.getRegionId())
                                .securityGroupId(groupId)
                                .build()).toList();
                    }).flatMap(Collection::stream)
                    .toList();

            authorizeSecurityGroupRequestList.forEach(authorizeSecurityGroupRequest -> {
                // Asynchronously get the return value of the API request
                CompletableFuture<AuthorizeSecurityGroupResponse> response =
                        client.authorizeSecurityGroup(authorizeSecurityGroupRequest);

//        // Synchronously get the return value of the API request
                AuthorizeSecurityGroupResponse resp;
                try {
                    resp = response.get();
                    AuthorizeSecurityGroupResponseBody body = resp.getBody();
                    String requestId = body.getRequestId();
                    log.info("requestId : {}, body: {}", requestId, body);
                } catch (InterruptedException | ExecutionException e) {
                    throw new RuntimeException(e);
                }
            });

            // Finally, close the client
            client.close();
        });
    }

    /**
     * 创建 所需 EcsGroup
     */
    @Override
    public void authorizeSecurityGroup(List<String> ips, int policy) {
        List<EcsProperties.AliEcs> aliEcsList = ecsProperties.getAliEcs();
        if (CollectionUtil.isEmpty(aliEcsList)){
            return;
        }
        authorizeSecurityGroup(ips
                .stream()
                .map(ip -> aliEcsList
                        .stream()
                        .map(aliEcs -> {
                            AliEcsGroup aliEcsGroup = new AliEcsGroup();
                            aliEcsGroup.setProtocol(ProtocolEnum.ALL);
                            aliEcsGroup.setGroupId(policy > 0 ? aliEcs.getTargetGroup().get("white") :
                                    aliEcs.getTargetGroup().get("black"));
                            aliEcsGroup.setPolicy(policy > 0 ? PolicyEnum.ACCEPT : PolicyEnum.DROP);
                            aliEcsGroup.setPortRange("-1/-1");
                            aliEcsGroup.setPriority("1");
                            aliEcsGroup.setIp(ip);
                            return aliEcsGroup;
                        })
                        .toList())
                .flatMap(Collection::stream)
                .toList());

    }

    @Override
    public void afterPropertiesSet() {
        EcsFactory.register("ALI-ECS", this);
    }

}

@Data
class AliEcsGroup {
    private String ip;
    private ProtocolEnum protocol;
    /**
     * 优先级 0-100 数字越小, 优先级越高
     */
    private String priority;
    /**
     * 安全组规则生效策略
     */
    private PolicyEnum policy;
    /**
     * TCP/UDP：取值范围为1~65535。使用正斜线（/）隔开起始端口和终止端口。例如：1/200。
     * ICMP：-1/-1。
     * GRE：-1/-1。
     * IpProtocol取值为ALL：-1/-1。
     */
    private String portRange;
    /**
     * 对应的 安全组分组
     */
    private List<String> groupId;
}

@Getter
@AllArgsConstructor
enum PolicyEnum {
    DROP("drop", "禁止访问"),
    ACCEPT("accept", "接受访问"),
    ;

    private final String code;

    private final  String desc;

}
@Getter
@AllArgsConstructor
enum ProtocolEnum {
    TCP("TCP", "TCP"),
    UDP("UDP", "UDP"),
    ICMP("ICMP", "ICMP"),
    ICMPv6("ICMPv6", "ICMPv6"),
    GRE("GRE", "GRE"),
    ALL("ALL", "支持所有协议"),
    ;
    private final String code;

    private final String desc;

}


