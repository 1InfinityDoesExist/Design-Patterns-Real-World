package com.realusecase.patterns;

import com.realusecase.patterns.builder.DataRetrievalRequest;

public class BuilderDesignPattern {

  public static void main(String[] args) {
    DataRetrievalRequest request =
        new DataRetrievalRequest.DataRetrievalRequestBuilder()
            .schemaId("schema-1")
            .pageNumber(2)
            .pageSize(50)
            .maskingEnabled(true)
            .build();
    System.out.println(
        "schemaId="
            + request.getSchemaId()
            + " page="
            + request.getPageNumber()
            + " size="
            + request.getPageSize()
            + " masking="
            + request.isMaskingEnabled());
  }
}
