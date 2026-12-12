package com.realusecase.patterns.template.concrete;

import com.realusecase.patterns.template.AbstractPayloadProcessor;

public class ContextPayloadProcessor extends AbstractPayloadProcessor {

  @Override
  public String resourceType() {
    return "CONTEXT";
  }
}
