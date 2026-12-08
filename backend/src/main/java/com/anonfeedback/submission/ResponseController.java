package com.anonfeedback.submission;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.anonfeedback.common.PageResponse;
import com.anonfeedback.submission.dto.ResponseItem;
import com.anonfeedback.submission.dto.SubmitResponseRequest;
import com.anonfeedback.support.TokenHasher;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class ResponseController {

    private static final String BROWSER_COOKIE = "fb_browser";

    private final ResponseService responseService;

    public ResponseController(ResponseService responseService) {
        this.responseService = responseService;
    }

    @PostMapping("/forms/public/{slug}/responses")
    public ResponseEntity<Void> submit(
            @PathVariable String slug,
            @RequestHeader(name = "X-Browser-Key", required = false) String headerKey,
            @CookieValue(name = BROWSER_COOKIE, required = false) String cookieKey,
            @Valid @RequestBody SubmitResponseRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String browserKey = headerKey;
        if (browserKey == null || browserKey.isBlank()) {
            if (cookieKey == null || cookieKey.isBlank()) {
                browserKey = TokenHasher.generateBrowserKey();
                ResponseCookie cookie = ResponseCookie.from(BROWSER_COOKIE, browserKey)
                        .httpOnly(true)
                        .secure(httpRequest.isSecure())
                        .sameSite("Lax")
                        .path("/")
                        .maxAge(Duration.ofDays(365))
                        .build();
                httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
            } else {
                browserKey = cookieKey;
            }
        }
        responseService.submit(slug, browserKey, request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/admin/responses")
    public PageResponse<ResponseItem> listResponses(
            @RequestHeader(name = "X-Admin-Token", required = false) String adminToken,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return responseService.listResponses(adminToken, page, size);
    }
}
