package com.smartexam;

import com.smartexam.dao.Database;
import com.smartexam.web.Server;
import java.nio.file.Path;

public final class Main {
    /** CSDL mẫu có trong git; app không ghi vào file này mà chỉ chép ra khi chưa có CSDL đang chạy. */
    public static final String DEFAULT_SAMPLE_DB = "data/demo/smartexam.sample.db";

    private Main() {}

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("SMARTEXAM_PORT", "8080"));
        String database = System.getenv().getOrDefault("SMARTEXAM_DB", "smartexam.db");
        Path sample = Path.of(System.getenv().getOrDefault("SMARTEXAM_SAMPLE_DB", DEFAULT_SAMPLE_DB));
        if (Database.copySampleIfMissing(Path.of(database), sample)) {
            System.out.println("Đã tạo " + database + " từ dữ liệu mẫu " + sample);
        }
        Server server = new Server(port, database, Path.of("public"));
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        server.start();
        System.out.println("SmartExam đang chạy tại http://localhost:" + port);
    }
}
