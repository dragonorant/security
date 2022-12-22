package com.group.security.factory;


import com.group.security.service.EcsService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class EcsFactory {
    public static Map<String, EcsService> ecsMap = new ConcurrentHashMap<>();

    public static EcsService getService(String cloudPlatform){
        return ecsMap.get(cloudPlatform);
    }

    public static void register(String cloudPlatform, EcsService ecsService){
        if (null == cloudPlatform || null == ecsService){
            return;
        }
        ecsMap.put(cloudPlatform, ecsService);
    }

    public static Map<String, EcsService> list(){
        return ecsMap;
    }


}
