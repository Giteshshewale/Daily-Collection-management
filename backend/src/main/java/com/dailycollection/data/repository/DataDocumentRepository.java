package com.dailycollection.data.repository;

import com.dailycollection.data.entity.DataDocument;
import com.dailycollection.data.entity.DataDocumentId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DataDocumentRepository extends JpaRepository<DataDocument, DataDocumentId> {
    List<DataDocument> findAllByCollectionName(String collectionName);
}
