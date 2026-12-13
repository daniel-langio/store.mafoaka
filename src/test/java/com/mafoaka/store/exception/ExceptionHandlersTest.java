package com.mafoaka.store.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.controller.RestProbe;
import com.mafoaka.store.endpoint.web.WebProbe;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ExceptionHandlersTest {
    private final MockMvc rest = MockMvcBuilders.standaloneSetup(new RestProbe()).setControllerAdvice(new ApiExceptionHandler()).build();
    private final MockMvc web = MockMvcBuilders.standaloneSetup(new WebProbe()).setControllerAdvice(new WebExceptionHandler()).build();

    @Test void restMapsEachExceptionToItsStatusAndTheErrorModel() throws Exception {
        rest.perform(get("/probe/bad")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400)).andExpect(jsonPath("$.message").value("bad input"));
        rest.perform(get("/probe/unauthorized")).andExpect(status().isUnauthorized());
        rest.perform(get("/probe/forbidden")).andExpect(status().isForbidden());
        rest.perform(get("/probe/missing")).andExpect(status().isNotFound());
        rest.perform(get("/probe/gone")).andExpect(status().isGone());
        rest.perform(get("/probe/internal")).andExpect(status().isInternalServerError());
        rest.perform(get("/probe/gateway")).andExpect(status().isBadGateway());
    }

    @Test void restMapsMalformedRequestsAndOversizedUploadsToBadRequest() throws Exception {
        rest.perform(get("/typed?id=nope")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        rest.perform(get("/typed")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        rest.perform(get("/probe/upload")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test void pagesAnswerWithTheBareStatus() throws Exception {
        web.perform(get("/probe/missing")).andExpect(status().isNotFound());
        web.perform(get("/probe/forbidden")).andExpect(status().isForbidden());
    }
}
