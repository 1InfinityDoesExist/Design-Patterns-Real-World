package com.realusecase.patterns;

import com.realusecase.patterns.proxy.CachingConstructServiceProxy;
import com.realusecase.patterns.proxy.ConstructServiceImpl;
import com.realusecase.patterns.proxy.IConstructService;

public class ProxyDesignPattern {

  public static void main(String[] args) {
    IConstructService service = new CachingConstructServiceProxy(new ConstructServiceImpl());
    System.out.println(service.fetch("1"));
    System.out.println(service.fetch("1"));
  }
}
