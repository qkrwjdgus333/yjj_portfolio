package com.hkcmc.yeonjije_reservation.global.config;

import java.io.IOException;
import java.time.Duration;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

// React 화면 파일(운영 jar의 static/, build.gradle buildFrontend)을 낸다
// - /assets/**: 빌드할 때 파일 이름에 해시가 붙어 내용이 바뀌면 이름도 바뀐다 → 1년 캐시
// - 그 밖(index.html, favicon 등): 매번 새 버전인지 확인 (배포 뒤 옛 화면이 남지 않게)
// - 화면 주소(/admin/reservations/12, /my/list 등)를 새로고침·직접 입력해도 index.html을 준다 (화면 이동은 React가 한다)
//   /api/**, /assets/**, 확장자가 있는 파일은 빼고 없으면 지금처럼 404 (없는 API는 JSON 오류)
// 개발 PC(bootRun)·테스트에는 static/에 화면이 없어 404 그대로다 (개발 중 화면은 vite가 띄운다)
@Configuration
public class FrontendResourceConfig implements WebMvcConfigurer {

    private static final String STATIC = "classpath:/static/";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(STATIC + "assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        // resourceChain(false): 찾은 결과를 캐시하지 않는다. 켜면 크기 제한 없는 캐시에 주소마다 남아,
        //   없는 화면 주소를 바꿔 가며 보내는 것만으로 메모리가 끝없이 찬다 (점검 8 H1). jar 안 파일이라 캐시가 없어도 빠르다
        // setUseLastModified(false): 수정 시각(=jar 파일 시각)으로 304를 주지 않는다. 예전 jar로 되돌리면 시각이 거꾸로 가서
        //   브라우저가 새 버전 index.html을 계속 쓰고, 옛 jar에 없는 새 /assets 파일을 찾다 빈 화면이 된다 (점검 8 M1)
        registry.addResourceHandler("/**")
                .addResourceLocations(STATIC)
                .setCacheControl(CacheControl.noCache())
                .setUseLastModified(false)
                .resourceChain(false)
                .addResolver(new ScreenFallbackResolver());
    }

    // 파일이 있으면 그 파일, 없고 화면 주소면 index.html
    static class ScreenFallbackResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource found = super.getResource(resourcePath, location);
            if (found != null || !isScreenPath(resourcePath)) {
                return found;
            }
            return super.getResource("index.html", location);
        }

        static boolean isScreenPath(String path) {
            String lastSegment = path.substring(path.lastIndexOf('/') + 1);
            return !path.equals("api") && !path.startsWith("api/") && !path.startsWith("assets/")
                    && !lastSegment.contains(".");
        }
    }
}
