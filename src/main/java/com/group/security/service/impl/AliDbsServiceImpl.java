package com.group.security.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.aliyun.auth.credentials.Credential;
import com.aliyun.auth.credentials.provider.StaticCredentialProvider;
import com.aliyun.sdk.service.rds20140815.AsyncClient;
import com.aliyun.sdk.service.rds20140815.models.ModifySecurityIpsRequest;
import com.aliyun.sdk.service.rds20140815.models.ModifySecurityIpsResponse;
import com.google.gson.Gson;
import com.group.security.config.EcsProperties;
import com.group.security.factory.EcsFactory;
import com.group.security.service.EcsService;
import darabonba.core.client.ClientOverrideConfiguration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

@Slf4j
@Service
public class AliDbsServiceImpl implements EcsService
{

    @Autowired
    EcsProperties ecsProperties;

    /**
     * policy 无用 --> 不去判断 policy
     */
    @Override
    public void authorizeSecurityGroup(List<String> ips, int policy) {
        List<EcsProperties.AliDb> aliDbs = ecsProperties.getAliDbs();
        if (CollectionUtil.isEmpty(aliDbs)){
            return;
        }

        aliDbs.forEach(aliDb -> {
            StaticCredentialProvider provider = StaticCredentialProvider.create(Credential.builder()
                    .accessKeyId(aliDb.getAccessKeyId())
                    .accessKeySecret(aliDb.getAccessKeySecret())
                    .build());

            AsyncClient client = AsyncClient.builder()
                    .region(aliDb.getRegionId()) // Region ID
                    .credentialsProvider(provider)
                    .overrideConfiguration(
                            ClientOverrideConfiguration.create()
                                    .setEndpointOverride(aliDb.getEndpoint())
                    )
                    .build();

            ModifySecurityIpsRequest modifySecurityIpsRequest = ModifySecurityIpsRequest.builder()
                    .securityIps(String.join(",", new HashSet<>(ips)))
                    .DBInstanceId(aliDb.getDbId())
                    .DBInstanceIPArrayName(aliDb.getWhiteName())
                    .build();

            CompletableFuture<ModifySecurityIpsResponse> response = client.modifySecurityIps(modifySecurityIpsRequest);
            ModifySecurityIpsResponse resp;
            try {
                resp = response.get();
                log.info("modifySecurityIps {}",new Gson().toJson(resp));
            } catch (InterruptedException | ExecutionException e) {
                throw new RuntimeException(e);
            }
            client.close();
        });

    }

    @Override
    public void afterPropertiesSet() {
        EcsFactory.register("ALI-DBS", this);
    }


}
