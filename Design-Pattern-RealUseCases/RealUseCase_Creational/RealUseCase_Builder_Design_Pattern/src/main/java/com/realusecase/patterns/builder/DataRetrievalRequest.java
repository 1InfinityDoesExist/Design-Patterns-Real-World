package com.realusecase.patterns.builder;

public class DataRetrievalRequest {

  private final String schemaId;
  private final int pageNumber;
  private final int pageSize;
  private final boolean maskingEnabled;

  private DataRetrievalRequest(DataRetrievalRequestBuilder builder) {
    this.schemaId = builder.schemaId;
    this.pageNumber = builder.pageNumber;
    this.pageSize = builder.pageSize;
    this.maskingEnabled = builder.maskingEnabled;
  }

  public String getSchemaId() {
    return schemaId;
  }

  public int getPageNumber() {
    return pageNumber;
  }

  public int getPageSize() {
    return pageSize;
  }

  public boolean isMaskingEnabled() {
    return maskingEnabled;
  }

  public static class DataRetrievalRequestBuilder {
    private String schemaId;
    private int pageNumber = 0;
    private int pageSize = 10;
    private boolean maskingEnabled = false;

    public DataRetrievalRequestBuilder schemaId(String schemaId) {
      this.schemaId = schemaId;
      return this;
    }

    public DataRetrievalRequestBuilder pageNumber(int pageNumber) {
      this.pageNumber = pageNumber;
      return this;
    }

    public DataRetrievalRequestBuilder pageSize(int pageSize) {
      this.pageSize = pageSize;
      return this;
    }

    public DataRetrievalRequestBuilder maskingEnabled(boolean maskingEnabled) {
      this.maskingEnabled = maskingEnabled;
      return this;
    }

    public DataRetrievalRequest build() {
      return new DataRetrievalRequest(this);
    }
  }
}
