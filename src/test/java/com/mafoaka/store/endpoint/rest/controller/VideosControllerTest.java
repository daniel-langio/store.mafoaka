package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.mapper.VideoMapper;
import com.mafoaka.store.endpoint.rest.validator.product.CreateProductValidator;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.video.StoredVideo;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.video.VideoResolver;
import com.mafoaka.store.service.video.VideoStore;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

class VideosControllerTest extends RestTestSupport {
    private final ProductService products = mock(ProductService.class);
    private final VideoStore store = mock(VideoStore.class);
    private final VideoResolver resolver = new VideoResolver();
    private final MockMvc mvc = mvc(new VideosController(products, store, resolver, new VideoMapper(), new ProductMapper(), new CreateProductValidator(resolver), currentUser));
    private final AppUser seller = AppUser.builder().id(randomUUID()).build();
    private static final String LINK = "https://youtu.be/dQw4w9WgXcQ";

    private Product withVideoUrl(UUID id) { return Product.builder().id(id).videoUrl(LINK).build(); }

    @Test void servesAnUploadedVideoCachedForAYear() throws Exception {
        String key = randomUUID().toString();
        when(store.read(key)).thenReturn(new StoredVideo(new byte[]{1, 2, 3}, "video/mp4"));
        mvc.perform(get("/v1/videos/" + key)).andExpect(status().isOk()).andExpect(content().contentType("video/mp4"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable")).andExpect(content().bytes(new byte[]{1, 2, 3}));
        mvc.perform(get("/v1/videos/" + key).header("Range", "bytes=1-2")).andExpect(status().isPartialContent()).andExpect(content().bytes(new byte[]{2, 3}));
    }

    @Test void anUnknownVideoIsNotFound() throws Exception {
        when(store.read("nope")).thenThrow(new NotFoundException("Video nope does not exist."));
        mvc.perform(get("/v1/videos/nope")).andExpect(status().isNotFound());
    }

    @Test void showsTheVideoOfAProductOrNotFound() throws Exception {
        UUID id = randomUUID(), bareId = randomUUID();
        when(products.get(id, null)).thenReturn(withVideoUrl(id));
        when(products.get(bareId, null)).thenReturn(Product.builder().id(bareId).build());
        mvc.perform(get("/v1/products/" + id + "/video")).andExpect(status().isOk()).andExpect(jsonPath("$.kind").value("youtube"))
                .andExpect(jsonPath("$.src").value("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?rel=0&modestbranding=1&playsinline=1&iv_load_policy=3&enablejsapi=1"));
        mvc.perform(get("/v1/products/" + bareId + "/video")).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Product " + bareId + " has no video."));
    }

    @Test void aSellerSetsTheVideoFromAFile() throws Exception {
        signIn(seller);
        UUID id = randomUUID();
        when(products.setVideoUpload(eq(id), any(Upload.class), eq(seller))).thenReturn(Product.builder().id(id).videoKey("vk").build());
        mvc.perform(multipart("/v1/products/" + id + "/video").file(new MockMultipartFile("video", "v.mp4", "video/mp4", new byte[]{1})).principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.kind").value("upload")).andExpect(jsonPath("$.src").value("/v1/videos/vk"));
        mvc.perform(multipart("/v1/products/" + id + "/video").file(new MockMultipartFile("video", "v.mp4", "video/mp4", new byte[0])).principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Attach the video as the part named video."));
        mvc.perform(multipart("/v1/products/" + id + "/video").principal(principal)).andExpect(status().isBadRequest());
    }

    @Test void aSellerSetsTheVideoFromALink() throws Exception {
        signIn(seller);
        UUID id = randomUUID();
        when(products.setVideoLink(id, LINK, seller)).thenReturn(withVideoUrl(id));
        mvc.perform(post("/v1/products/" + id + "/video").contentType(MediaType.APPLICATION_JSON).content("{\"url\":\" " + LINK + " \"}").principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.kind").value("youtube"));
        mvc.perform(post("/v1/products/" + id + "/video").contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"https://vimeo.com/1\"}").principal(principal))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/products/" + id + "/video").contentType(MediaType.APPLICATION_JSON).principal(principal)).andExpect(status().isBadRequest());
    }

    @Test void anAnonymousCallerCannotSetOrRemoveTheVideo() throws Exception {
        UUID id = randomUUID();
        mvc.perform(post("/v1/products/" + id + "/video").contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"" + LINK + "\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/v1/products/" + id + "/video")).andExpect(status().isUnauthorized());
    }

    @Test void deletingTheVideoReturnsItWithTheRemovalDate() throws Exception {
        signIn(seller);
        UUID id = randomUUID();
        when(products.removeVideo(id, seller)).thenReturn(withVideoUrl(id));
        mvc.perform(delete("/v1/products/" + id + "/video").principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.kind").value("youtube"))
                .andExpect(jsonPath("$.deletedAt").isNotEmpty());
        UUID otherId = randomUUID();
        when(products.removeVideo(otherId, seller)).thenThrow(new ForbiddenException("Only the seller or an admin can remove the video of this product."));
        mvc.perform(delete("/v1/products/" + otherId + "/video").principal(principal)).andExpect(status().isForbidden());
    }
}
