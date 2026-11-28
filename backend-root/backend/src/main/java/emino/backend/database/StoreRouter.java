package emino.backend.database;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.EnumMap;
import java.util.Map;

/**
 * Tworzy proxy interfejsu store'a, które każde wywołanie przekazuje do implementacji
 * odpowiadającej bazie z {@link DatabaseContext}.
 */
public final class StoreRouter<T> {

    private final Class<T> storeType;
    private final Map<DatabaseType, T> targets = new EnumMap<>(DatabaseType.class);

    private StoreRouter(Class<T> storeType) {
        this.storeType = storeType;
    }

    public static <T> StoreRouter<T> of(Class<T> storeType) {
        return new StoreRouter<>(storeType);
    }

    public StoreRouter<T> on(DatabaseType type, T target) {
        targets.put(type, target);
        return this;
    }

    @SuppressWarnings("unchecked")
    public T build() {
        Map<DatabaseType, T> routes = new EnumMap<>(targets);
        return (T) Proxy.newProxyInstance(storeType.getClassLoader(), new Class<?>[] { storeType },
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return handleObjectMethod(proxy, method, args, routes);
                    }
                    DatabaseType type = DatabaseContext.current();
                    T target = routes.get(type);
                    if (target == null) {
                        throw new DatabaseUnavailableException(type);
                    }
                    try {
                        return method.invoke(target, args);
                    } catch (InvocationTargetException ex) {
                        throw ex.getTargetException();
                    }
                });
    }

    private Object handleObjectMethod(Object proxy, Method method, Object[] args, Map<DatabaseType, T> routes) {
        return switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> "RoutingStore<" + storeType.getSimpleName() + ">" + routes.keySet();
        };
    }
}
