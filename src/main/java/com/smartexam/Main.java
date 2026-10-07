package com.smartexam;

import com.smartexam.web.Server;
import java.nio.file.Path;

public final class Main {
    private Main() {}
    public static void main(String[] args)throws Exception{
        int port=Integer.parseInt(System.getenv().getOrDefault("SMARTEXAM_PORT","8080"));String database=System.getenv().getOrDefault("SMARTEXAM_DB","smartexam.db");Server server=new Server(port,database, Path.of("public"));Runtime.getRuntime().addShutdownHook(new Thread(server::close));server.start();System.out.println("SmartExam đang chạy tại http://localhost:"+port);
    }
}
