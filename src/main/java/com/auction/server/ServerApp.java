package com.auction.server;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;

public class ServerApp
{
    private static final int PORT = 12345;

    private static final String API_PREFIX = "API:";
    private static final ExecutorService CLIEN_EXECUTOR = new ThreadPoolExecutor
    (PORT, PORT, PORT, null, null);
}