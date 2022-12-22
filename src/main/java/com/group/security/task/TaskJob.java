package com.group.security.task;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.group.security.config.EcsProperties;
import com.group.security.factory.EcsFactory;
import com.group.security.service.EcsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class TaskJob implements CommandLineRunner {
    /**
     * 存储 上次的 ip, 为空时, 直接替换本次的ip
     * 不为空时, 判断是否存在当前ip, 存在不管, 不存在新增, 并删除掉原先的
     */
    private static final Set<String> ipSet = new HashSet<>(2);

    private static long num = 0;

    @Autowired
    EcsProperties ecsProperties;

    /**
     * 每两个小时执行一次
     */
    @Scheduled(cron = "0 0 0/2 * * ?")
    public void task(){
        log.info("job start {}", num += 1);
        Boolean enable = ecsProperties.getEnable();
        if (!enable){
            if (log.isDebugEnabled()){
                log.debug("并未开启");
            }
            return;
        }
        try {
            HttpRequest request = HttpRequest.get("https://ifconfig.me/");
            request.header("Accept", "application/json");
            HttpResponse response = request.execute();
            String localInternetIP = response.body();

            log.info("localInternetIP : {}", localInternetIP);
            // 为空, 直接进行 设置
            if (CollectionUtil.isEmpty(ipSet)){
                ipSet.add(localInternetIP);
            }else {
                // 是否包含
                // 不含不处理
                if (!ipSet.contains(localInternetIP)){
                    ipSet.clear();
                    ipSet.add(localInternetIP);
                }
            }

            Map<String, EcsService> ecsMap = EcsFactory.list();
            log.info("ecs map {}", ecsMap);
            if (CollectionUtil.isEmpty(ecsMap)){
                return;
            }
            ecsMap.values().forEach(ecsService -> {
                ecsService.authorizeSecurityGroup(List.of(localInternetIP), 1);
            });


        }catch (Exception e){
            e.printStackTrace();
        }finally {
            if (num > Long.MAX_VALUE - 10){
                num = 0;
                log.info("num return to zero");
            }
        }


    }

    /**
     * 每次启动, 必定运行一次
     */
    @Override
    public void run(String... args) {
        long start = System.currentTimeMillis();
        log.info("start : {}", start);
        try {
            Thread.sleep(1000 * 5);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }finally {
            long end = System.currentTimeMillis();
            log.info("end : {},consuming : {}", end, end - start);
            task();
        }
    }
}
