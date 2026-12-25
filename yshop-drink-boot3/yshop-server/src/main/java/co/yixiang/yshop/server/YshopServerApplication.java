package co.yixiang.yshop.server;

import co.yixiang.yshop.framework.common.util.date.DateUtils;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

/**
 * 项目的启动类
 * @author yshop
 */
@SuppressWarnings("SpringComponentScan") // 忽略 IDEA 无法识别 ${yshop.info.base-package}
@SpringBootApplication(scanBasePackages = {"${yshop.info.base-package}.server", "${yshop.info.base-package}.module"})
public class YshopServerApplication {

    public static void main(String[] args){
        TimeZone.setDefault(TimeZone.getTimeZone(DateUtils.TIME_ZONE_DEFAULT));
        try {
            SpringApplication.run(YshopServerApplication.class, args);
        } catch (Throwable failure) {
            // Spring đã ghi lý do vào log. Thoát hẳn để Docker thấy backend chưa chạy: nếu không,
            // luồng dọn bộ nhớ của thư viện captcha giữ tiến trình sống dù backend không phục vụ được.
            System.exit(1);
        }
    }

}
