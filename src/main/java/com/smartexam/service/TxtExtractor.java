package com.smartexam.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TxtExtractor implements DocumentExtractor {
    private static final Pattern HEADER = Pattern.compile("\\[(MCQ|TF)(?:\\|D:([1-3]))?]", Pattern.CASE_INSENSITIVE);
    private static final Pattern KEY = Pattern.compile("^([A-Za-z_]+)\\s*[:.]\\s*(.*)$");
    private static final Set<String> CONTINUABLE = Set.of("Q","HINT","ANALYSIS","REASONING","SOLUTION");

    private record Block(String topic, List<String> tags, List<String> lines) {}

    @Override
    public ExtractionResult extract(String content) {
        List<QuestionDraft> questions = new ArrayList<>();
        List<ExtractionResult.ImportError> errors = new ArrayList<>();
        List<Block> blocks = blocks(content);
        for (int i = 0; i < blocks.size(); i++) {
            try { questions.add(parse(blocks.get(i))); }
            catch (RuntimeException exception) { errors.add(new ExtractionResult.ImportError(i + 1, exception.getMessage())); }
        }
        if (blocks.isEmpty()) errors.add(new ExtractionResult.ImportError(0, "Không tìm thấy block [MCQ] hoặc [TF]"));
        return new ExtractionResult(questions, errors);
    }

    private List<Block> blocks(String content) {
        List<Block> result = new ArrayList<>();
        String topic = null;
        List<String> fileTags = List.of();
        List<String> current = null;
        String blockTopic = null;
        List<String> blockTags = List.of();
        for (String raw : content.split("\\R", -1)) {
            String line = raw.trim();
            if (line.toUpperCase(Locale.ROOT).startsWith("#TOPIC:")) { topic=line.substring(line.indexOf(':')+1).trim(); continue; }
            if (line.toUpperCase(Locale.ROOT).startsWith("#TAGS:")) { fileTags=parseTags(line.substring(line.indexOf(':')+1)); continue; }
            if (HEADER.matcher(line).matches()) {
                if (current != null) result.add(new Block(blockTopic, blockTags, current));
                current = new ArrayList<>(); current.add(line); blockTopic=topic; blockTags=fileTags; continue;
            }
            if (line.equals("---")) {
                if (current != null) result.add(new Block(blockTopic, blockTags, current));
                current=null; continue;
            }
            if (current != null) current.add(raw);
        }
        if (current != null) result.add(new Block(blockTopic, blockTags, current));
        return result;
    }

    private QuestionDraft parse(Block block) {
        if (block.topic()==null || block.topic().isBlank()) throw new IllegalArgumentException("thiếu #TOPIC trước block");
        Matcher header=HEADER.matcher(block.lines().get(0));
        if(!header.matches())throw new IllegalArgumentException("header không hợp lệ");
        String type=header.group(1).toUpperCase(Locale.ROOT);int difficulty=header.group(2)==null?1:Integer.parseInt(header.group(2));
        Map<String,String> fields=new LinkedHashMap<>();String last=null;
        for(String raw:block.lines().subList(1,block.lines().size())){
            if(raw.isBlank())continue;Matcher matcher=KEY.matcher(raw.trim());
            if(matcher.matches()){
                String original=matcher.group(1);String key=normalizeKey(original,type);
                if(!validKey(key,type))throw new IllegalArgumentException("key không hợp lệ: "+original);
                fields.put(key,matcher.group(2).trim());last=key;
            }else if(last!=null&&CONTINUABLE.contains(last)){fields.put(last,fields.get(last)+" "+raw.trim());}
            else throw new IllegalArgumentException("dòng không nhận dạng: "+raw.trim());
        }
        String stem=required(fields.get("Q"),"thiếu Q");String solution=required(fields.get("SOLUTION"),"thiếu SOLUTION");
        Set<String> tags=new LinkedHashSet<>(block.tags());tags.addAll(parseTags(fields.get("TAGS")));
        List<QuestionDraft.OptionDraft> options=new ArrayList<>();
        if(type.equals("MCQ")){
            String answer=required(fields.get("ANS"),"thiếu ANS").toUpperCase(Locale.ROOT);
            if(!List.of("A","B","C","D").contains(answer))throw new IllegalArgumentException("MCQ ANS phải là A, B, C hoặc D");
            for(int i=0;i<4;i++){String key=String.valueOf("ABCD".charAt(i));options.add(new QuestionDraft.OptionDraft(required(fields.get(key),"thiếu lựa chọn "+key),key.equals(answer),fields.get("EXPLAIN_"+key)));}
        }else{
            String[] answers=required(fields.get("ANS"),"thiếu ANS").replace(',',' ').trim().split("\\s+");
            if(answers.length!=4)throw new IllegalArgumentException("TF ANS phải có 4 giá trị Đ/S");
            for(int i=0;i<4;i++){String key=String.valueOf("abcd".charAt(i));options.add(new QuestionDraft.OptionDraft(required(fields.get(key),"thiếu mệnh đề "+key),tf(answers[i]),fields.get("EXPLAIN_"+key)));}
        }
        return new QuestionDraft(block.topic(),type,stem,difficulty,List.copyOf(tags),fields.get("ANALYSIS"),fields.get("HINT"),fields.get("REASONING"),solution,options);
    }

    private String normalizeKey(String key,String type){
        if(type.equals("MCQ")&&key.length()==1&&"abcd".contains(key))return key.toUpperCase(Locale.ROOT);
        if(type.equals("TF")&&key.length()==1&&"ABCD".contains(key))return key.toLowerCase(Locale.ROOT);
        String upper=key.toUpperCase(Locale.ROOT);
        if(Set.of("Q","ANS","TAGS","HINT","ANALYSIS","REASONING","SOLUTION").contains(upper))return upper;
        if(upper.startsWith("EXPLAIN_")&&key.length()==9)return "EXPLAIN_"+key.charAt(8);
        return key;
    }
    private boolean validKey(String key,String type){return Set.of("Q","ANS","TAGS","HINT","ANALYSIS","REASONING","SOLUTION").contains(key)||(type.equals("MCQ")&&List.of("A","B","C","D","EXPLAIN_A","EXPLAIN_B","EXPLAIN_C","EXPLAIN_D").contains(key))||(type.equals("TF")&&List.of("a","b","c","d","EXPLAIN_a","EXPLAIN_b","EXPLAIN_c","EXPLAIN_d").contains(key));}
    private boolean tf(String token){String value=token.toUpperCase(Locale.ROOT);if(List.of("D","Đ","T","TRUE","ĐÚNG").contains(value))return true;if(List.of("S","F","FALSE","SAI").contains(value))return false;throw new IllegalArgumentException("giá trị TF không hợp lệ: "+token);}
    private List<String> parseTags(String value){if(value==null||value.isBlank())return List.of();return Arrays.stream(value.split(",")).map(String::trim).map(v->v.toLowerCase(Locale.ROOT)).filter(v->!v.isEmpty()).distinct().toList();}
    private String required(String value,String message){if(value==null||value.isBlank())throw new IllegalArgumentException(message);return value.trim();}
}
