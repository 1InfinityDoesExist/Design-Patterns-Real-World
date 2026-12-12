package com.realusecase.patterns.prototype;

import java.util.ArrayList;
import java.util.List;

public class EntitySchema {

  private String schemaId;
  private List<String> attributes;

  public EntitySchema(String schemaId, List<String> attributes) {
    this.schemaId = schemaId;
    this.attributes = attributes;
  }

  public EntitySchema cloneSchema() {
    return new EntitySchema(schemaId, new ArrayList<>(attributes));
  }

  public String getSchemaId() {
    return schemaId;
  }

  public List<String> getAttributes() {
    return attributes;
  }
}
