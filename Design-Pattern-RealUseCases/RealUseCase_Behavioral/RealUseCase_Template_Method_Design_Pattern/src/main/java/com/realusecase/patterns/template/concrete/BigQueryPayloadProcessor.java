package com.realusecase.patterns.template.concrete;

import com.realusecase.patterns.template.AbstractPayloadProcessor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BigQueryPayloadProcessor extends AbstractPayloadProcessor {

  @Override
  public String resourceType() {
    return "BIGQUERY";
  }

  @Override
  protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {
    List<Map<String, Object>> sanitized = new ArrayList<>();
    for (Map<String, Object> row : data) {
      Map<String, Object> out = new LinkedHashMap<>();
      for (Map.Entry<String, Object> entry : row.entrySet()) {
        out.put(entry.getKey().replaceAll("[^a-z0-9_]", "_"), entry.getValue());
      }
      sanitized.add(out);
    }
    return sanitized;
  }
}
