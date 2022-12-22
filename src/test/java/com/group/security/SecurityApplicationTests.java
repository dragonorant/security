package com.group.security;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.group.security.config.EcsProperties;
import com.group.security.service.impl.HuaweiEcsServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

@Slf4j
@SpringBootTest(classes = SecurityApplication.class)
@RunWith(SpringRunner.class)
class SecurityApplicationTests {

    @Autowired
    EcsProperties ecsProperties;
    @Autowired
    HuaweiEcsServiceImpl huaweiEcsService;

    @Test
    public void ecsTest() {
//        EcsService ali = EcsFactory.getService("ALI");
//        EcsService huawei = EcsFactory.getService("HUAWEI-ECS");
//        huawei.authorizeSecurityGroup(List.of("192.168.2.254"), 1);
    }

    public static void main(String[] args) {
        HttpRequest request = HttpRequest.get("https://ifconfig.me/");
        log.info("{}", request);
        request.header("Accept", "application/json");
        HttpResponse response = request.execute();
        String body = response.body();
        log.info("{}", body);
    }

}
