package com.hkcmc.yeonjije_reservation.notification.tool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

// 운영 메일 설정으로 테스트 메일 1통을 보낸다 (배포 스크립트 install.ps1·set-mail.ps1이 쓴다. README "패키지로 설치")
// 앱과 같은 JDK·JVM 옵션(truststore)·메일 설정으로 보내야 의미가 있다: PowerShell(.NET)은 Windows 인증서 저장소를 믿어서
// 백신(Kaspersky)이 암호화 연결을 가로채도 성공하지만, Java 앱은 자기 truststore만 믿어 실패할 수 있다
// - 서버 주소·계정은 앱과 같은 YJJ_MAIL_* 환경 변수에서, 연결 옵션(STARTTLS 필수, 시간 제한 등)은 jar 안의 설정 파일에서 읽는다
// - 1통만 보내고 실패해도 다시 보내지 않는다: 비밀번호가 틀렸을 때 되풀이하면 메일 계정이 잠길 수 있다
// - 서버(Spring)는 띄우지 않는다. 비밀번호는 출력하지 않는다
// 실행: java -cp yeonjije-reservation.jar -Dloader.main=com.hkcmc.yeonjije_reservation.notification.tool.MailTestTool
//       org.springframework.boot.loader.launch.PropertiesLauncher [받는 주소, 없으면 YJJ_MAIL_FROM]
public final class MailTestTool {

    static final List<String> REQUIRED = List.of("YJJ_MAIL_HOST", "YJJ_MAIL_USERNAME", "YJJ_MAIL_PASSWORD", "YJJ_MAIL_FROM");
    private static final String MAIL_PROPERTIES = "spring.mail.properties.";

    private MailTestTool() {
    }

    public static void main(String[] args) {
        Map<String, String> env = System.getenv();
        List<String> missing = missing(env);
        if (!missing.isEmpty()) {
            System.err.println("메일 설정이 비어 있습니다: " + String.join(", ", missing));
            System.exit(2);
        }
        String to = args.length > 0 ? args[0] : env.get("YJJ_MAIL_FROM");
        try {
            send(env, to);
            System.out.println("테스트 메일 발송 성공: " + to + " (받은편지함·스팸함을 확인하세요)");
        } catch (Exception e) {
            System.err.println("테스트 메일 발송 실패 (다시 보내지 않습니다)");
            describe(e).forEach(System.err::println);
            System.exit(1);
        }
    }

    static List<String> missing(Map<String, String> env) {
        return REQUIRED.stream().filter(name -> env.get(name) == null || env.get(name).isBlank()).toList();
    }

    private static void send(Map<String, String> env, String to) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(env.get("YJJ_MAIL_HOST"));
        sender.setPort(Integer.parseInt(env.getOrDefault("YJJ_MAIL_PORT", "587").strip()));
        sender.setUsername(env.get("YJJ_MAIL_USERNAME"));
        sender.setPassword(env.get("YJJ_MAIL_PASSWORD"));
        sender.setDefaultEncoding("UTF-8");
        sender.setJavaMailProperties(mailProperties());

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(env.get("YJJ_MAIL_FROM"));
        message.setTo(to);
        message.setSubject("[연지재] 메일 발송 테스트");
        message.setText("연지재 회의실 예약 서버의 메일 설정 확인용 테스트 메일입니다. 답장하지 않아도 됩니다.");
        sender.send(message);
    }

    // 앱이 쓰는 연결 옵션(spring.mail.properties.*) 그대로. 운영 설정 파일에 같은 이름이 있으면 그 값
    static Properties mailProperties() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yaml"), new ClassPathResource("application-prod.yaml"));
        Properties loaded = yaml.getObject();
        Properties result = new Properties();
        loaded.forEach((key, value) -> {
            String name = key.toString();
            if (name.startsWith(MAIL_PROPERTIES)) {
                result.setProperty(name.substring(MAIL_PROPERTIES.length()), value.toString());
            }
        });
        return result;
    }

    // 원인을 겉에서 안쪽까지 한 줄씩, 맨 끝에 무엇을 확인할지
    static List<String> describe(Throwable error) {
        List<String> lines = new ArrayList<>();
        StringBuilder all = new StringBuilder();
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            String line = cause.getClass().getName() + ": " + cause.getMessage();
            lines.add("  원인: " + line);
            all.append(line).append('\n');
        }
        lines.add("  확인: " + hint(all.toString()));
        return lines;
    }

    private static String hint(String all) {
        if (all.contains("AuthenticationFailed") || all.contains("535")) {
            return "아이디·비밀번호를 확인하세요. 같은 값으로 되풀이하면 메일 계정이 잠길 수 있습니다";
        }
        if (all.contains("PKIX") || all.contains("SSLHandshake") || all.contains("convert socket to TLS")) {
            return "Java가 메일 서버 인증서를 믿지 못했습니다. 백신(Kaspersky)의 암호화 연결 검사를 의심하세요 (README \"문제 해결: 백신\")";
        }
        if (all.contains("UnknownHost") || all.contains("ConnectException") || all.contains("SocketTimeout")
                || all.contains("Couldn't connect")) {
            return "메일 서버에 연결하지 못했습니다. 서버 주소·포트(YJJ_MAIL_HOST·YJJ_MAIL_PORT)와 서버의 밖으로 나가는 방화벽을 확인하세요";
        }
        return "위 원인 문구를 확인하세요";
    }
}
