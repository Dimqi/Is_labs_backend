package com.example.is_lab1.config.cache;

import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.internal.identitymaps.CacheKey;
import org.eclipse.persistence.internal.identitymaps.WeakCacheKey;
import org.eclipse.persistence.internal.identitymaps.WeakIdentityMap;
import org.eclipse.persistence.internal.sessions.AbstractSession;
import org.infinispan.Cache;
import org.infinispan.manager.EmbeddedCacheManager;

public class InfinispanIdentityMap extends WeakIdentityMap {
    private final Cache<Object, Object> region;

    public InfinispanIdentityMap(int size, ClassDescriptor descriptor, AbstractSession session, boolean isolated) {
        super(size, descriptor, session, isolated);
        EmbeddedCacheManager manager = (EmbeddedCacheManager) session.getProperty(EclipseLinkCacheConfig.CACHE_MANAGER);
        region = manager.getCache(descriptor.getJavaClassName());
    }

    @Override
    public CacheKey createCacheKey(Object primaryKey, Object object, Object writeLockValue, long readTime) {
        return new InfinispanCacheKey(primaryKey, object, writeLockValue, readTime, isIsolated, region);
    }

    @Override
    protected CacheKey putCacheKeyIfAbsent(CacheKey candidate) {
        CacheKey previous = super.putCacheKeyIfAbsent(candidate);
        if (previous == null) {
            ((InfinispanCacheKey) candidate).attach();
        }
        return previous;
    }

    @Override
    public Object remove(CacheKey key) {
        Object removed = super.remove(key);
        if (key instanceof InfinispanCacheKey retainedKey) {
            retainedKey.detach();
        }
        return removed;
    }

    private static final class InfinispanCacheKey extends WeakCacheKey {
        // Keyed by lock instance so replacing an identity map cannot reuse data from the old map.
        private final Object token = new Object();
        private final Cache<Object, Object> region;
        private volatile boolean attached;

        InfinispanCacheKey(Object primaryKey, Object object, Object writeLockValue, long readTime,
                           boolean isolated, Cache<Object, Object> region) {
            super(primaryKey, object, writeLockValue, readTime, isolated);
            this.region = region;
        }

        @Override
        public Object getObject() {
            Object retained = attached ? region.get(token) : null;
            // A live EclipseLink reference can outlast eviction without losing its identity or lock.
            return retained != null ? retained : super.getObject();
        }

        @Override
        public synchronized void setObject(Object object) {
            super.setObject(object);
            if (attached) {
                if (object == null) {
                    region.remove(token);
                } else {
                    region.put(token, object);
                }
            }
        }

        synchronized void attach() {
            Object object = super.getObject();
            if (object != null) {
                region.put(token, object);
            }
            attached = true;
        }

        synchronized void detach() {
            attached = false;
            region.remove(token);
        }
    }
}
