package com.anonfeedback.form;

import com.anonfeedback.form.dto.AdminFormResponse;
import com.anonfeedback.form.dto.CreateFormRequest;
import com.anonfeedback.form.dto.CreateFormResponse;
import com.anonfeedback.form.dto.PatchFormRequest;
import com.anonfeedback.form.dto.PublicFormResponse;

public interface FormService {

    CreateFormResponse createForm(CreateFormRequest request);

    PublicFormResponse getPublicForm(String slug);

    AdminFormResponse getAdminForm(String adminToken);

    AdminFormResponse updateAdminForm(String adminToken, PatchFormRequest request);
}
