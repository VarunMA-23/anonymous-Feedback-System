package com.anonfeedback.form;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.anonfeedback.form.dto.AdminFormResponse;
import com.anonfeedback.form.dto.CreateFormRequest;
import com.anonfeedback.form.dto.CreateFormResponse;
import com.anonfeedback.form.dto.PatchFormRequest;
import com.anonfeedback.form.dto.PublicFormResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class FormController {

    private final FormService formService;

    public FormController(FormService formService) {
        this.formService = formService;
    }

    @PostMapping("/forms")
    public ResponseEntity<CreateFormResponse> createForm(@Valid @RequestBody CreateFormRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(formService.createForm(request));
    }

    @GetMapping("/forms/public/{slug}")
    public PublicFormResponse getPublicForm(@PathVariable String slug) {
        return formService.getPublicForm(slug);
    }

    @GetMapping("/admin/form")
    public AdminFormResponse getAdminForm(
            @RequestHeader(name = "X-Admin-Token", required = false) String adminToken) {
        return formService.getAdminForm(adminToken);
    }

    @PatchMapping("/admin/form")
    public AdminFormResponse updateAdminForm(
            @RequestHeader(name = "X-Admin-Token", required = false) String adminToken,
            @RequestBody PatchFormRequest request) {
        return formService.updateAdminForm(adminToken, request);
    }
}
