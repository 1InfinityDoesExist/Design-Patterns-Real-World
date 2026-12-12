package com.realusecase.patterns;

import com.realusecase.patterns.template.AbstractPayloadProcessor;
import com.realusecase.patterns.template.concrete.BigQueryPayloadProcessor;
import com.realusecase.patterns.template.concrete.ContextPayloadProcessor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TemplateMethodDesignPattern {

  public static void main(String[] args) {
    List<Map<String, Object>> data = new ArrayList<>();
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("First Name", "avinash");
    row.put("EMAIL", "a@b.com");
    data.add(row);

    AbstractPayloadProcessor context = new ContextPayloadProcessor();
    AbstractPayloadProcessor bigquery = new BigQueryPayloadProcessor();
    System.out.println(context.resourceType() + " -> " + context.processPayload(data));
    System.out.println(bigquery.resourceType() + " -> " + bigquery.processPayload(data));
  }
}
