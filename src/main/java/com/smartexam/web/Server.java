package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.MaterialDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.exception.SmartExamException;
import com.smartexam.service.AuthService;
import com.smartexam.service.CourseService;
import com.smartexam.service.ExamService;
import com.smartexam.service.ExtractorFactory;
import com.smartexam.service.GradingService;
import com.smartexam.service.QuestionService;
import com.smartexam.service.RandomExamGenerator;
import com.smartexam.service.RecommendationService;
import com.smartexam.service.TopicExamGenerator;
import com.smartexam.service.WeaknessExamGenerator;
import com.smartexam.util.JsonUtil;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Server implements AutoCloseable {
    private final Database database;private final HttpServer server;private final Router router=new Router();private final Path publicRoot;private final ExecutorService executor;
    public Server(int port,String databasePath,Path publicRoot)throws IOException{
        this.publicRoot=publicRoot.toAbsolutePath().normalize();database=new Database(databasePath);server=HttpServer.create(new InetSocketAddress(port),0);wire();server.createContext("/",this::handle);executor=Executors.newFixedThreadPool(Math.max(4,Runtime.getRuntime().availableProcessors()));server.setExecutor(executor);
    }
    public void start(){server.start();}
    /** Cổng đang lắng nghe (hữu ích khi tạo server với cổng 0 trong test). */
    public int port(){return server.getAddress().getPort();}
    private void wire(){
        UserDao users=new UserDao(database);CourseDao courses=new CourseDao(database);TopicDao topics=new TopicDao(database);TagDao tags=new TagDao(database);QuestionDao questions=new QuestionDao(database,tags);MaterialDao materials=new MaterialDao(database);ExamDao exams=new ExamDao(database,questions);AttemptDao attempts=new AttemptDao(database);
        SessionStore sessions=new SessionStore(users);QuestionService questionService=new QuestionService(questions,topics,courses,tags,new ExtractorFactory());
        AuthHandler auth=new AuthHandler(new AuthService(users),sessions);CourseHandler course=new CourseHandler(new CourseService(courses,topics),sessions);QuestionHandler question=new QuestionHandler(questionService,sessions);TagHandler tag=new TagHandler(tags,sessions);
        ExamService examService=new ExamService(exams,topics,users,new RandomExamGenerator(questions),new TopicExamGenerator(questions),new WeaknessExamGenerator(questions,attempts));ExamHandler exam=new ExamHandler(examService,new GradingService(exams,attempts,examService),sessions);StatsHandler stats=new StatsHandler(new RecommendationService(attempts),attempts,questionService,users,sessions);MaterialHandler material=new MaterialHandler(questionService,questions,materials,sessions,Path.of("data/materials"));
        router.add("POST","/api/register",auth::register);router.add("POST","/api/login",auth::login);router.add("POST","/api/logout",auth::logout);router.add("GET","/api/me",auth::me);
        router.add("GET","/api/courses",course::courses);router.add("POST","/api/courses",course::createCourse);router.add("PUT","/api/courses/:id",course::updateCourse);router.add("DELETE","/api/courses/:id",course::deleteCourse);router.add("GET","/api/topics",course::topics);router.add("POST","/api/topics",course::createTopic);router.add("PUT","/api/topics/:id",course::updateTopic);router.add("DELETE","/api/topics/:id",course::deleteTopic);
        router.add("POST","/api/materials/upload",material::upload);router.add("GET","/api/questions",question::list);router.add("POST","/api/questions/import",question::importContent);router.add("POST","/api/questions/validate",question::validate);router.add("PUT","/api/questions/:id",question::update);router.add("DELETE","/api/questions/:id",question::delete);
        router.add("GET","/api/tags",tag::list);router.add("POST","/api/tags",tag::create);router.add("PUT","/api/tags/:id",tag::update);router.add("DELETE","/api/tags/:id",tag::delete);router.add("GET","/api/exams",exam::list);router.add("POST","/api/exams/generate",exam::generate);router.add("PUT","/api/exams/:id/regenerate",exam::regenerate);router.add("GET","/api/exams/:id",exam::get);router.add("POST","/api/exams/:id/start",exam::start);router.add("POST","/api/attempts",exam::submit);router.add("GET","/api/attempts/:id",exam::review);router.add("GET","/api/stats/:studentId",stats::stats);router.add("GET","/api/students",stats::students);
    }
    private void handle(HttpExchange exchange)throws IOException{
        try{
            if(exchange.getRequestURI().getPath().startsWith("/api/")){if(!router.dispatch(exchange))HttpUtil.sendJson(exchange,404,Map.of("error","API không tồn tại"));return;}
            staticFile(exchange);
        }catch(SmartExamException exception){System.err.println(exception);HttpUtil.sendJson(exchange,exception.httpStatus(),Map.of("error",exception.getMessage()));}
        catch(WebException exception){HttpUtil.sendJson(exchange,exception.status(),Map.of("error",exception.getMessage()));}
        catch(SecurityException exception){HttpUtil.sendJson(exchange,403,Map.of("error",exception.getMessage()));}
        catch(NumberFormatException exception){HttpUtil.sendJson(exchange,400,Map.of("error","Giá trị số không hợp lệ"));}
        catch(IllegalArgumentException exception){HttpUtil.sendJson(exchange,400,Map.of("error",exception.getMessage()==null?"Dữ liệu không hợp lệ":exception.getMessage()));}
        catch(Exception exception){exception.printStackTrace();HttpUtil.sendJson(exchange,500,Map.of("error","Lỗi máy chủ"));}
    }
    private void staticFile(HttpExchange exchange)throws IOException{
        if(!"GET".equals(exchange.getRequestMethod())){HttpUtil.sendJson(exchange,405,Map.of("error","Method không hỗ trợ"));return;}
        String requested=exchange.getRequestURI().getPath();if(requested.equals("/"))requested="/index.html";Path file=publicRoot.resolve(requested.substring(1)).normalize();if(!file.startsWith(publicRoot)||!Files.isRegularFile(file)){HttpUtil.sendJson(exchange,404,Map.of("error","Trang không tồn tại"));return;}
        byte[] bytes=Files.readAllBytes(file);exchange.getResponseHeaders().set("Content-Type",contentType(file));exchange.getResponseHeaders().set("X-Content-Type-Options","nosniff");exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
    }
    private String contentType(Path path){String name=path.getFileName().toString();if(name.endsWith(".html"))return "text/html; charset=utf-8";if(name.endsWith(".css"))return "text/css; charset=utf-8";if(name.endsWith(".js"))return "text/javascript; charset=utf-8";if(name.endsWith(".svg"))return "image/svg+xml";if(name.endsWith(".png"))return "image/png";if(name.endsWith(".jpg")||name.endsWith(".jpeg"))return "image/jpeg";return "application/octet-stream";}
    /** Dừng nhận request, tắt luồng xử lý (để JVM thoát được) rồi đóng CSDL. */
    @Override public void close(){server.stop(0);executor.shutdown();database.close();}
}
