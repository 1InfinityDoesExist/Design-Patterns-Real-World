package com.realusecase.patterns.template;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

public abstract class AbstractPayloadProcessor {

  public final List<Map<String, Object>> processPayload(List<Map<String, Object>> data) {
    return transform(
        data.stream()
            .map(row -> renameKeys(row, String::toLowerCase))
            .collect(Collectors.toList()));
  }

  protected static Map<String, Object> renameKeys(
      Map<String, Object> row, UnaryOperator<String> rename) {
    Map<String, Object> out = new LinkedHashMap<>();
    row.forEach((key, value) -> out.put(rename.apply(key), value));
    return out;
  }

  protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {
    return data;
  }

  public abstract String resourceType();
}
