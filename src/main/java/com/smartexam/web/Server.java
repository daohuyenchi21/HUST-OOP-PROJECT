package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.MaterialDao;
import com.smartexam.dao.ProgressDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.ReviewDao;
import com.smartexam.dao.SessionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.service.AuthService;
import com.smartexam.service.BalancedExamGenerator;
import com.smartexam.service.CourseService;
import com.smartexam.service.ExamService;
import com.smartexam.service.ExtractorFactory;
import com.smartexam.service.GradingService;
import com.smartexam.service.ProgressService;
import com.smartexam.service.QuestionService;
import com.smartexam.service.RandomExamGenerator;
import com.smartexam.service.ExamExpiredException;
import com.smartexam.service.RecommendationService;
import com.smartexam.service.ReviewService;
import com.smartexam.service.TopicExamGenerator;
import com.smartexam.service.WeaknessExamGenerator;
import com.smartexam.util.JsonUtil;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executors;

public final class Server implements AutoCloseable {
    private final Database database;private final HttpServer server;private final Router router=new Router();private final Path publicRoot;
    public Server(int port,String databasePath,Path publicRoot)throws IOException{
        this.publicRoot=publicRoot.toAbsolutePath().normalize();database=new Database(databasePath);server=HttpServer.create(new InetSocketAddress(port),0);wire();server.createContext("/",this::handle);server.setExecutor(Executors.newFixedThreadPool(Math.max(4,Runtime.getRuntime().availableProcessors())));
    }
    public void start(){server.start();}
    private void wire(){
        UserDao users=new UserDao(database);CourseDao courses=new CourseDao(database);TopicDao topics=new TopicDao(database);TagDao tags=new TagDao(database);QuestionDao questions=new QuestionDao(database,tags);MaterialDao materials=new MaterialDao(database);ExamDao exams=new ExamDao(database,questions);AttemptDao attempts=new AttemptDao(database);
        SessionStore sessions=new SessionStore(users,new SessionDao(database));QuestionService questionService=new QuestionService(questions,topics,courses,tags,new ExtractorFactory());
        AuthHandler auth=new AuthHandler(new AuthService(users),sessions);CourseHandler course=new CourseHandler(new CourseService(courses,topics),sessions);QuestionHandler question=new QuestionHandler(questionService,sessions);TagHandler tag=new TagHandler(tags,sessions);
        ReviewService reviewService=new ReviewService(new ReviewDao(database),questions,exams,attempts,topics);
        ExamService examService=new ExamService(exams,topics,new RandomExamGenerator(questions),new TopicExamGenerator(questions),new WeaknessExamGenerator(questions,attempts),new BalancedExamGenerator(questions));ExamHandler exam=new ExamHandler(examService,new GradingService(exams,attempts),reviewService,sessions);ReviewHandler review=new ReviewHandler(reviewService,sessions);StatsHandler stats=new StatsHandler(new RecommendationService(attempts),attempts,questionService,sessions,new ProgressService(new ProgressDao(database),courses,topics));MaterialHandler material=new MaterialHandler(questionService,questions,materials,sessions,Path.of("data/materials"));
        router.add("POST","/api/register",auth::register);router.add("POST","/api/login",auth::login);router.add("POST","/api/logout",auth::logout);router.add("GET","/api/me",auth::me);
        router.add("GET","/api/courses",course::courses);router.add("POST","/api/courses",course::createCourse);router.add("PUT","/api/courses/:id",course::updateCourse);router.add("DELETE","/api/courses/:id",course::deleteCourse);router.add("GET","/api/topics",course::topics);router.add("POST","/api/topics",course::createTopic);router.add("PUT","/api/topics/:id",course::updateTopic);router.add("DELETE","/api/topics/:id",course::deleteTopic);
        router.add("POST","/api/materials/upload",material::upload);router.add("GET","/api/questions",question::list);router.add("POST","/api/questions/import",question::importContent);router.add("POST","/api/questions/validate",question::validate);router.add("GET","/api/topics/:id/summary",course::summary);router.add("PUT","/api/topics/:id/summary",course::setSummary);router.add("DELETE","/api/topics/:id/summary",course::clearSummary);router.add("POST","/api/questions/approve",question::approveBatch);router.add("POST","/api/questions/delete",question::deleteBatch);router.add("PUT","/api/questions/:id",question::update);router.add("DELETE","/api/questions/:id",question::delete);
        router.add("GET","/api/tags",tag::list);router.add("POST","/api/tags",tag::create);router.add("PUT","/api/tags/:id",tag::update);router.add("DELETE","/api/tags/:id",tag::delete);router.add("GET","/api/exams",exam::list);router.add("POST","/api/exams/generate",exam::generate);router.add("GET","/api/exams/availability",question::availability);router.add("PUT","/api/exams/:id/regenerate",exam::regenerate);router.add("GET","/api/exams/:id",exam::get);router.add("POST","/api/attempts/start",exam::start);router.add("POST","/api/attempts",exam::submit);router.add("POST","/api/review/submit",review::submit);router.add("GET","/api/review-set",review::list);router.add("PUT","/api/review-set/:questionId",review::flag);router.add("GET","/api/attempts/:id",exam::review);router.add("GET","/api/stats/:studentId",stats::stats);router.add("GET","/api/progress/:studentId",stats::progressOverview);router.add("GET","/api/progress/:studentId/courses/:courseId",stats::progressCourse);
        ExamAdminHandler examAdmin=new ExamAdminHandler(new com.smartexam.service.ExamAdminService(exams,questions,questionService),sessions);
        router.add("GET","/api/exams/:id/manage",examAdmin::manage);router.add("DELETE","/api/exams/:id",examAdmin::delete);router.add("POST","/api/exams/:id/questions",examAdmin::add);router.add("PUT","/api/exams/:id/questions/:questionId",examAdmin::update);router.add("DELETE","/api/exams/:id/questions/:questionId",examAdmin::remove);router.add("POST","/api/exams/:id/questions/:questionId/sync",examAdmin::sync);router.add("GET","/api/questions/:id/copies",examAdmin::copies);router.add("POST","/api/questions/:id/sync",examAdmin::syncBank);
    }
    private void handle(HttpExchange exchange)throws IOException{
        try{
            if(exchange.getRequestURI().getPath().startsWith("/api/")){if(!router.dispatch(exchange))HttpUtil.sendJson(exchange,404,Map.of("error","API không tồn tại"));return;}
            staticFile(exchange);
        }catch(WebException exception){HttpUtil.sendJson(exchange,exception.status(),Map.of("error",exception.getMessage()));}
        catch(ExamExpiredException exception){HttpUtil.sendJson(exchange,409,Map.of("error",exception.getMessage()));}
        catch(SecurityException exception){HttpUtil.sendJson(exchange,403,Map.of("error",exception.getMessage()));}
        catch(IllegalArgumentException exception){HttpUtil.sendJson(exchange,400,Map.of("error",exception.getMessage()==null?"Dữ liệu không hợp lệ":exception.getMessage()));}
        catch(Exception exception){exception.printStackTrace();HttpUtil.sendJson(exchange,500,Map.of("error","Lỗi máy chủ"));}
    }
    private void staticFile(HttpExchange exchange)throws IOException{
        if(!"GET".equals(exchange.getRequestMethod())){HttpUtil.sendJson(exchange,405,Map.of("error","Method không hỗ trợ"));return;}
        String requested=exchange.getRequestURI().getPath();if(requested.equals("/"))requested="/index.html";Path file=publicRoot.resolve(requested.substring(1)).normalize();if(!file.startsWith(publicRoot)||!Files.isRegularFile(file)){HttpUtil.sendJson(exchange,404,Map.of("error","Trang không tồn tại"));return;}
        byte[] bytes=Files.readAllBytes(file);exchange.getResponseHeaders().set("Content-Type",contentType(file));exchange.getResponseHeaders().set("X-Content-Type-Options","nosniff");exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
    }
    private String contentType(Path path){String name=path.getFileName().toString();if(name.endsWith(".html"))return "text/html; charset=utf-8";if(name.endsWith(".css"))return "text/css; charset=utf-8";if(name.endsWith(".js"))return "text/javascript; charset=utf-8";if(name.endsWith(".svg"))return "image/svg+xml";if(name.endsWith(".png"))return "image/png";if(name.endsWith(".jpg")||name.endsWith(".jpeg"))return "image/jpeg";return "application/octet-stream";}
    @Override public void close(){server.stop(1);database.close();}
}
