package com.realusecase.patterns.template;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractPayloadProcessor {

  public final List<Map<String, Object>> processPayload(List<Map<String, Object>> data) {
    List<Map<String, Object>> lowered = new ArrayList<>();
    for (Map<String, Object> row : data) {
      Map<String, Object> out = new LinkedHashMap<>();
      for (Map.Entry<String, Object> entry : row.entrySet()) {
        out.put(entry.getKey().toLowerCase(), entry.getValue());
      }
      lowered.add(out);
    }
    return transform(lowered);
  }

  protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {
    return data;
  }

  public abstract String resourceType();
}
