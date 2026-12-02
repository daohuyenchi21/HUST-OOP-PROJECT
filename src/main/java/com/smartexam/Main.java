package com.smartexam;

import com.smartexam.web.Server;
import java.nio.file.Path;

public final class Main {
    private Main() {}
    public static void main(String[] args)throws Exception{
        String env=System.getenv("SMARTEXAM_PORT")!=null?System.getenv("SMARTEXAM_PORT"):System.getenv().getOrDefault("PORT","8080");int port=Integer.parseInt(env);String url=System.getenv("DATABASE_URL");String database=url!=null&&!url.isBlank()?url:System.getenv().getOrDefault("SMARTEXAM_DB","smartexam.db");if(com.smartexam.dao.Database.isPostgres(database)){String admin=System.getenv("SMARTEXAM_ADMIN_PASSWORD");if(admin==null||admin.length()<8||admin.equals("admin123")){System.err.println("Khi dùng Postgres phải đặt SMARTEXAM_ADMIN_PASSWORD (>= 8 ký tự, khác admin123).");System.exit(2);}}Server server=new Server(port,database, Path.of("public"));Runtime.getRuntime().addShutdownHook(new Thread(server::close));server.start();System.out.println("SmartExam đang chạy tại http://localhost:"+port);
    }
}
