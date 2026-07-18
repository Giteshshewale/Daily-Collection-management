package com.dailycollection.data.service;

import com.dailycollection.data.dto.BatchOperation;
import com.dailycollection.data.entity.DataDocument;
import com.dailycollection.data.entity.DataDocumentId;
import com.dailycollection.data.repository.DataDocumentRepository;
import com.dailycollection.exception.ResourceNotFoundException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DataDocumentService {
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_-]{0,79}");
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_.:-]{0,159}");

    private final DataDocumentRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<JsonNode> list(String collectionName) {
        validate(collectionName, "collection name", SAFE_NAME);
        return repository.findAllByCollectionName(collectionName).stream().map(this::toJson).toList();
    }

    @Transactional(readOnly = true)
    public JsonNode get(String collectionName, String documentId) {
        return toJson(require(collectionName, documentId));
    }

    @Transactional
    public JsonNode write(String collectionName, String documentId, JsonNode input, boolean merge) {
        validateKeys(collectionName, documentId);
        DataDocumentId id = new DataDocumentId(collectionName, documentId);
        DataDocument document = repository.findById(id).orElseGet(() -> {
            DataDocument created = new DataDocument();
            created.setCollectionName(collectionName);
            created.setDocumentId(documentId);
            return created;
        });
        JsonNode next = input.deepCopy();
        if (merge && document.getPayload() != null) {
            ObjectNode merged = (ObjectNode) parse(document.getPayload()).deepCopy();
            input.fields().forEachRemaining(entry -> {
                if (entry.getValue().isNull()) merged.remove(entry.getKey());
                else merged.set(entry.getKey(), entry.getValue());
            });
            next = merged;
        }
        if (next.isObject()) ((ObjectNode) next).put("id", documentId);
        document.setPayload(stringify(next));
        return toJson(repository.save(document));
    }

    @Transactional
    public void delete(String collectionName, String documentId) {
        validateKeys(collectionName, documentId);
        repository.deleteById(new DataDocumentId(collectionName, documentId));
    }

    @Transactional
    public void batch(List<BatchOperation> operations) {
        operations.forEach(operation -> {
            if ("delete".equalsIgnoreCase(operation.type())) delete(operation.collectionName(), operation.documentId());
            else write(operation.collectionName(), operation.documentId(), operation.data(), operation.merge());
        });
    }

    private DataDocument require(String collectionName, String documentId) {
        validateKeys(collectionName, documentId);
        return repository.findById(new DataDocumentId(collectionName, documentId))
            .orElseThrow(() -> new ResourceNotFoundException("Document not found."));
    }

    private JsonNode toJson(DataDocument document) {
        JsonNode node = parse(document.getPayload());
        if (node.isObject()) ((ObjectNode) node).put("id", document.getDocumentId());
        return node;
    }

    private JsonNode parse(String value) {
        try { return objectMapper.readTree(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Stored document is invalid.", exception); }
    }

    private String stringify(JsonNode value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalArgumentException("Document is invalid.", exception); }
    }

    private void validateKeys(String collectionName, String documentId) {
        validate(collectionName, "collection name", SAFE_NAME);
        validate(documentId, "document id", SAFE_ID);
    }

    private void validate(String value, String label, Pattern pattern) {
        if (value == null || !pattern.matcher(value).matches()) throw new IllegalArgumentException("Invalid " + label + ".");
    }
}
