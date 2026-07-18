package com.dailycollection.data.entity;

import java.io.Serializable;

public record DataDocumentId(String collectionName, String documentId) implements Serializable {
}
