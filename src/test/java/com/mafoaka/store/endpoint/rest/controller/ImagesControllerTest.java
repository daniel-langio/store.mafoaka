package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ImageResponseMapper;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.service.product.ImageStore;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

class ImagesControllerTest extends RestTestSupport {
    private final ImageStore images = mock(ImageStore.class);
    private final MockMvc mvc = mvc(new ImagesController(images, new ImageResponseMapper()));

    @Test void servesAPhotoCachedForAYear() throws Exception {
        String key = randomUUID().toString();
        when(images.read(key, "full")).thenReturn(new byte[]{1});
        mvc.perform(get("/v1/images/" + key + "/full")).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"));
    }

    @Test void anUnknownPhotoIsNotFound() throws Exception {
        when(images.read("nope", "thumb")).thenThrow(new NotFoundException("Image nope/thumb does not exist."));
        mvc.perform(get("/v1/images/nope/thumb")).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
    }
}
