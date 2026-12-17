package com.mafoaka.store.repository.implementation;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.mafoaka.store.model.apikey.ApiKey;
import com.mafoaka.store.repository.jpa.JpaApiKeyRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

class ApiKeyRepositoryImplTest {
    private final JpaApiKeyRepository jpa = mock(JpaApiKeyRepository.class);
    private final ApiKeyRepositoryImpl repository = new ApiKeyRepositoryImpl(jpa);
    private final ApiKey key = ApiKey.builder().id(randomUUID()).build();

    @Test void delegatesTheLookupsAndTheSave() {
        when(jpa.findById(key.id())).thenReturn(Optional.of(key));
        when(jpa.findByHash("h")).thenReturn(Optional.of(key));
        when(jpa.save(key)).thenReturn(key);
        assertEquals(Optional.of(key), repository.findById(key.id()));
        assertEquals(Optional.of(key), repository.findByHash("h"));
        assertSame(key, repository.save(key));
    }

    @Test void aPageIsBoundedAndNewestFirst() {
        UUID userId = randomUUID();
        when(jpa.findByUserId(eq(userId), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(key)));
        assertEquals(List.of(key), repository.findPageByUserId(userId, 3, 1000));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(jpa).findByUserId(eq(userId), pageable.capture());
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals(500, pageable.getValue().getPageSize());
        assertEquals("createdAt: DESC,id: ASC", pageable.getValue().getSort().toString());
    }
}
