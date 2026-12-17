package com.mafoaka.store.model;

import static org.junit.jupiter.api.Assertions.*;

import com.mafoaka.store.model.apikey.ApiKey;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.cart.CartItem;
import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Every field of every entity goes through its builder, its accessor and its copy; the no-argument constructor is the one Hibernate uses. */
class EntityBuildersTest {
    private Object sample(Class<?> type) {
        if (type == UUID.class) return UUID.randomUUID();
        if (type == String.class) return "x";
        if (type == boolean.class) return true;
        if (type == int.class) return 7;
        if (type == Long.class) return 9L;
        if (type == BigDecimal.class) return BigDecimal.TEN;
        if (type == Instant.class) return Instant.parse("2026-12-13T08:30:00Z");
        return type.getEnumConstants()[1];
    }

    @Test void everyFieldSurvivesTheBuilderAndACopy() throws Exception {
        for (Class<?> type : List.of(AppUser.class, ApiKey.class, Article.class, Product.class, ProductImage.class, Favorite.class, CartItem.class, OrderRecord.class, Download.class, SiteSettings.class, FeaturedFilter.class)) {
            Object builder = type.getMethod("builder").invoke(null);
            Map<String, Object> expected = new HashMap<>();
            for (Method setter : builder.getClass().getDeclaredMethods()) {
                if (setter.getParameterCount() != 1 || !setter.getReturnType().equals(builder.getClass())) continue;
                Object value = sample(setter.getParameterTypes()[0]);
                setter.invoke(builder, value);
                expected.put(setter.getName(), value);
            }
            Object built = builder.getClass().getMethod("build").invoke(builder);
            Object copy = built.getClass().getMethod("toBuilder").invoke(built);
            Object rebuilt = copy.getClass().getMethod("build").invoke(copy);
            assertFalse(expected.isEmpty(), type.getSimpleName());
            for (var field : expected.entrySet()) {
                assertEquals(field.getValue(), type.getMethod(field.getKey()).invoke(built), type.getSimpleName() + "." + field.getKey());
                assertEquals(field.getValue(), type.getMethod(field.getKey()).invoke(rebuilt), type.getSimpleName() + "." + field.getKey());
            }
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            assertNotNull(constructor.newInstance());
        }
    }
}
