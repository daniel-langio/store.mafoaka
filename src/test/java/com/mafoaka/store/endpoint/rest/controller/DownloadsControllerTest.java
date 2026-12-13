package com.mafoaka.store.endpoint.rest.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.DownloadResponseMapper;
import com.mafoaka.store.exception.GoneException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.order.DownloadContent;
import com.mafoaka.store.service.order.DownloadService;
import java.io.ByteArrayInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

class DownloadsControllerTest extends RestTestSupport {
    private final DownloadService downloads = mock(DownloadService.class);
    private final MockMvc mvc = mvc(new DownloadsController(downloads, new DownloadResponseMapper(downloads)));

    @Test void streamsTheFileAsAnAttachment() throws Exception {
        when(downloads.open("t")).thenReturn(new DownloadContent("a b.pdf", new ByteArrayInputStream(new byte[0]), "r"));
        mvc.perform(get("/v1/downloads/t")).andExpect(request().asyncStarted()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("a b.pdf")));
    }

    @Test void answersTheErrorModelForUnknownAndUsedLinks() throws Exception {
        when(downloads.open("none")).thenThrow(new NotFoundException("This download link does not exist."));
        when(downloads.open("used")).thenThrow(new GoneException("This download link has expired or was already used."));
        mvc.perform(get("/v1/downloads/none")).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(get("/v1/downloads/used")).andExpect(status().isGone()).andExpect(jsonPath("$.message").value("This download link has expired or was already used."));
    }
}
