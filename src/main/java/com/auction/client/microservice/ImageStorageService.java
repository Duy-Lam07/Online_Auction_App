package com.auction.client.microservice;

import java.io.File;

public interface ImageStorageService {
    String upload(File source) throws ServiceOperationException, ValidationException;
}