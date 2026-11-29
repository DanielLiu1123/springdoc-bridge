package springdocbridge.protobuf;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.function.Function;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springframework.util.ReflectionUtils;

final class SpringDocTypeResolver {

    private SpringDocTypeResolver() {}

    static Function<Type, Class<?>> forProvider(ObjectMapperProvider provider) {
        // springdoc's Jackson 2 and 3 lines give jsonMapper() different return types. A direct call
        // would bind this converter to one Jackson generation at compile time.
        try {
            Method getter = ObjectMapperProvider.class.getMethod("jsonMapper");
            Object mapper = ReflectionUtils.invokeMethod(getter, provider);
            return switch (getter.getReturnType().getName()) {
                case "com.fasterxml.jackson.databind.ObjectMapper" -> {
                    var jackson2 = (com.fasterxml.jackson.databind.ObjectMapper) mapper;
                    yield type -> {
                        var javaType = jackson2.constructType(type);
                        return javaType == null ? null : javaType.getRawClass();
                    };
                }
                case "tools.jackson.databind.ObjectMapper" -> {
                    var jackson3 = (tools.jackson.databind.ObjectMapper) mapper;
                    yield type -> {
                        var javaType = jackson3.constructType(type);
                        return javaType == null ? null : javaType.getRawClass();
                    };
                }
                default -> throw new IllegalStateException("Unsupported springdoc mapper: " + getter.getReturnType());
            };
        } catch (NoSuchMethodException ex) {
            throw new IllegalStateException("Missing springdoc ObjectMapperProvider.jsonMapper()", ex);
        }
    }
}
