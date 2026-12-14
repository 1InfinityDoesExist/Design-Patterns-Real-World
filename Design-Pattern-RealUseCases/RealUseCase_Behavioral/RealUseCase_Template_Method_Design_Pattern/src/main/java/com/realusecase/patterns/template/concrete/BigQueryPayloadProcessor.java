package com.realusecase.patterns.template.concrete;

import com.realusecase.patterns.template.AbstractPayloadProcessor;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class BigQueryPayloadProcessor extends AbstractPayloadProcessor {

  @Override
  public String resourceType() {
    return "BIGQUERY";
  }

  @Override
  protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {
    return data.stream()
        .map(row -> renameKeys(row, key -> key.replaceAll("[^a-z0-9_]", "_")))
        .collect(Collectors.toList());
  }
}
