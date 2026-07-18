package com.dailycollection.data.controller;

import com.dailycollection.common.response.ApiResponse;
import com.dailycollection.data.dto.BatchOperation;
import com.dailycollection.data.dto.DataWriteRequest;
import com.dailycollection.data.service.DataDocumentService;
import com.dailycollection.util.RequestContext;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/data")
@RequiredArgsConstructor
public class DataDocumentController {
    private final DataDocumentService service;
    private final RequestContext requestContext;

    @GetMapping("/{collectionName}")
    public ApiResponse<List<JsonNode>> list(@PathVariable String collectionName) {
        return ApiResponse.success(requestContext.requestId(), "Documents loaded.", service.list(collectionName));
    }

    @GetMapping("/{collectionName}/{documentId}")
    public ApiResponse<JsonNode> get(@PathVariable String collectionName, @PathVariable String documentId) {
        return ApiResponse.success(requestContext.requestId(), "Document loaded.", service.get(collectionName, documentId));
    }

    @PutMapping("/{collectionName}/{documentId}")
    public ApiResponse<JsonNode> write(@PathVariable String collectionName, @PathVariable String documentId,
                                       @Valid @RequestBody DataWriteRequest request) {
        return ApiResponse.success(requestContext.requestId(), "Document saved.", service.write(collectionName, documentId, request.data(), request.merge()));
    }

    @DeleteMapping("/{collectionName}/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String collectionName, @PathVariable String documentId) {
        service.delete(collectionName, documentId);
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<Void>> batch(@Valid @RequestBody List<@Valid BatchOperation> operations) {
        service.batch(operations);
        return ResponseEntity.ok(ApiResponse.success(requestContext.requestId(), "Transaction committed.", null));
    }
}
