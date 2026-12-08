package com.anonfeedback.submission;

import com.anonfeedback.common.PageResponse;
import com.anonfeedback.submission.dto.ResponseItem;
import com.anonfeedback.submission.dto.SubmitResponseRequest;

public interface ResponseService {

    void submit(String slug, String browserKey, SubmitResponseRequest request);

    PageResponse<ResponseItem> listResponses(String adminToken, int page, int size);
}
