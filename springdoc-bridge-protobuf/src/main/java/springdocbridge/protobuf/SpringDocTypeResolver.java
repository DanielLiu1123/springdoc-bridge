package springdocbridge.protobuf;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.Objects;
import java.util.function.Function;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springframework.util.ReflectionUtils;

final class SpringDocTypeResolver {

    private SpringDocTypeResolver() {}

    static Function<Type, Class<?>> forProvider(ObjectMapperProvider provider) {
        // Select the Jackson API once. Ask the provider for its current mapper on each lookup
        // as springdoc can rebuild the mapper after a swagger-core customizer is registered.
        try {
            Method getter = ObjectMapperProvider.class.getMethod("jsonMapper");
            return switch (getter.getReturnType().getName()) {
                case "com.fasterxml.jackson.databind.ObjectMapper" ->
                    type -> {
                        var mapper = (com.fasterxml.jackson.databind.ObjectMapper)
                                ReflectionUtils.invokeMethod(getter, provider);
                        var javaType = Objects.requireNonNull(mapper, "springdoc JSON mapper")
                                .constructType(type);
                        return javaType == null ? null : javaType.getRawClass();
                    };
                case "tools.jackson.databind.ObjectMapper" ->
                    type -> {
                        var javaType = provider.jsonMapper().constructType(type);
                        return javaType == null ? null : javaType.getRawClass();
                    };
                default -> throw new IllegalStateException("Unsupported springdoc mapper: " + getter.getReturnType());
            };
        } catch (NoSuchMethodException ex) {
            throw new IllegalStateException("Missing springdoc ObjectMapperProvider.jsonMapper()", ex);
        }
    }
}
