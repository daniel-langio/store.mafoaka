package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.exception.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** Throws each exception so the advice can be tested. */
@RestController
public class RestProbe {
    @GetMapping("/probe/{kind}") public String fail(@PathVariable String kind) {
            switch (kind) {
                case "bad": throw new BadRequestException("bad input");
                case "unauthorized": throw new UnauthorizedException("sign in");
                case "forbidden": throw new ForbiddenException("not yours");
                case "missing": throw new NotFoundException("nothing");
                case "gone": throw new GoneException("used");
                case "internal": throw new InternalServerException("broken");
                case "gateway": throw new BadGatewayException("papi");
                case "conflict": throw new ConflictException("already there");
                case "state": throw new IllegalStateException("password of the database");
                default: throw new MaxUploadSizeExceededException(1);
            }
        }

    @GetMapping("/typed") public String typed(@RequestParam java.util.UUID id) { return id.toString(); }
}
