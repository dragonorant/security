package com.group.security.cache;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.StampedLock;
import java.util.function.Function;
@Slf4j
public final class Cache<K, V> {

    private final StampedLock lock = new StampedLock();

    private static class CacheHolder {
        private final static Cache cache = new Cache<>();

    }

    public static <K, V> Cache<K, V> getInstance() {
        return CacheHolder.cache;
    }


    /**
     * 命中数，即命中缓存计数
     */
    private final LongAdder hitCount = new LongAdder();
    /**
     * 丢失数，即未命中缓存计数
     */
    private final LongAdder missCount = new LongAdder();

    private Cache() {
        map = new ConcurrentHashMap<>();
        expireMap = new ConcurrentHashMap<>();
        // 默认启动 清理线程
        CachePruneTimer.INSTANCE.schedule(this::prune);
    }

    // 存储缓存对象
    private final ConcurrentHashMap<K, CacheObject<K, V>> map;
    private final ConcurrentHashMap<K, String> expireMap;


    public void put(K key, V value, String expireTime) {
        final long stamp = lock.writeLock();
        try {
            // 将对象放入缓存
            map.put(key, new CacheObject<>(key, value, expireTime));
            expireMap.put(key, expireTime);
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    public V get(K key) {
        long stamp = lock.tryOptimisticRead();
        CacheObject<K, V> object = map.get(key);
        if(!lock.validate(stamp)){
            // 有写线程修改了此对象，悲观读
            stamp = lock.readLock();
            try {
                object = map.get(key);
            } finally {
                lock.unlockRead(stamp);
            }
        }

        // 从缓存中获取对象
        if (object == null) {
            missCount.increment();
            return null;
        }
        // 判断对象是否过期
        if (object.isExpired()) {
            remove(key);
            return null;
        }
        hitCount.increment();
        return object.value();
    }

    public boolean containsKey(K key) {
        final long stamp = lock.readLock();
        try {
            // 从缓存中获取对象
            final CacheObject<K, V> object = map.get(key);
            return object != null;
        } finally {
            lock.unlockRead(stamp);
        }
    }

    public void remove(K key) {
        final long stamp = lock.readLock();
        try {
            // 从缓存中获取对象
            final CacheObject<K, V> object = map.get(key);
            if (object == null) {
                return;
            }
            // 从缓存中删除对象
            map.remove(key);
            expireMap.remove(key);
        } finally {
            lock.unlockRead(stamp);
        }
    }

    /**
     * 清理过期对象
     */
    public void prune() {
        log.info(" 定时器执行 ---- {}", LocalDateTime.now());
        final long stamp = lock.writeLock();
        try {
            for (Map.Entry<K, CacheObject<K, V>> entry : map.entrySet()) {
                CacheObject<K, V> value = entry.getValue();
                if (null != value){
                    if (value.isExpired()) {
                        remove(entry.getKey());
                    }
                }
            }
        } finally {
            lock.unlockWrite(stamp);
        }
    }


    public void clear() {
        final long stamp = lock.readLock();
        try {
            // 清空缓存
            map.clear();
            expireMap.clear();
        } finally {
            lock.unlockRead(stamp);
        }
    }

    public int size() {
        // 返回缓存大小
        return map.size();
    }

    /**
     * computeIfAbsent(key, k -> value);
     * <p>
     * 赋予新值, 判断旧值是否过期, 如未过期, 则返回旧值, 否则返回新值
     */
    public V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) {
        // 从缓存中获取对象
        CacheObject<K, V> object = map.get(key);
        if (object != null) {
            // 判断对象是否过期
            if (object.isExpired()) {
                remove(key);
            } else {
                // 返回对象的值
                return object.getValue();
            }
        }

        // 执行计算，并将结果存储在缓存中
        V value = mappingFunction.apply(key);
        map.put(key, new CacheObject<>(key, value, expireMap.get(key)));
        // 返回计算结果
        return value;
    }

    /**
     * @return 命中数
     */
    public long getHitCount() {
        return hitCount.sum();
    }

    /**
     * @return 丢失数
     */
    public long getMissCount() {
        return missCount.sum();
    }


    private record CacheObject<K, V>(K key, V value, String expireTime) {

        public boolean isExpired() {
            OffsetDateTime dateTime = OffsetDateTime.parse(expireTime);
            // 提前5分钟的判断
            Duration duration = Duration.between(dateTime, OffsetDateTime.now().plusMonths(5));
            // 判断时间差是否为正, 为true 说明过期
            return duration.isNegative();
        }

        public V getValue() {
            return value;
        }

        public K getKey() {
            return key;
        }

        public String getExpireTime() {
            return expireTime;
        }
    }


}
