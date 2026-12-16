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
        rest.perform(get("/probe/unauthorized")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401)).andExpect(jsonPath("$.message").value("sign in"));
        rest.perform(get("/probe/forbidden")).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403)).andExpect(jsonPath("$.message").value("not yours"));
        rest.perform(get("/probe/missing")).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404)).andExpect(jsonPath("$.message").value("nothing"));
        rest.perform(get("/probe/conflict")).andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409)).andExpect(jsonPath("$.message").value("already there"));
        rest.perform(get("/probe/gone")).andExpect(status().isGone()).andExpect(jsonPath("$.status").value(410)).andExpect(jsonPath("$.message").value("used"));
        rest.perform(get("/probe/internal")).andExpect(status().isInternalServerError()).andExpect(jsonPath("$.status").value(500)).andExpect(jsonPath("$.message").value("broken"));
        rest.perform(get("/probe/gateway")).andExpect(status().isBadGateway()).andExpect(jsonPath("$.status").value(502)).andExpect(jsonPath("$.message").value("papi"));
    }

    @Test void restSaysWhichParameterIsWrongOrMissingWithoutFrameworkText() throws Exception {
        rest.perform(get("/typed?id=nope")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("The parameter id is invalid: 'nope' is not a valid UUID."));
        rest.perform(get("/typed")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("The parameter id is required."));
    }

    @Test void restAnswersAnOversizedUploadWithTheLimits() throws Exception {
        rest.perform(get("/probe/upload")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Upload too large (an image is 5 MB at most, a product file 25 MB, and a request 32 MB in total)."));
    }

    @Test void aServerFaultIsA500WithASentenceThatGivesNothingAway() throws Exception {
        rest.perform(get("/probe/state")).andExpect(status().isInternalServerError()).andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Something went wrong on our side. Try again later."));
    }

    @Test void pagesAnswerWithTheBareStatus() throws Exception {
        web.perform(get("/probe/missing")).andExpect(status().isNotFound());
        web.perform(get("/probe/forbidden")).andExpect(status().isForbidden());
        web.perform(get("/probe/conflict")).andExpect(status().isConflict());
    }
}
