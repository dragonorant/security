package com.group.security.service;

import org.springframework.beans.factory.InitializingBean;

import java.util.List;

public interface EcsService extends InitializingBean {

    void authorizeSecurityGroup(List<String> ips, int policy);

}
