package vn.datsan.backend;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BackendApplication {

	public static void main(String[] args) {
		useCanonicalVietnamTimeZone();
		SpringApplication.run(BackendApplication.class, args);
	}

	/**
	 * Windows đặt múi giờ JVM là tên cũ "Asia/Saigon". Driver PostgreSQL gửi tên này lúc kết nối và
	 * PostgreSQL 17 từ chối ("invalid value for parameter TimeZone"). Đổi sang tên chuẩn của cùng
	 * múi giờ nên giờ giấc không thay đổi.
	 */
	private static void useCanonicalVietnamTimeZone() {
		if ("Asia/Saigon".equals(TimeZone.getDefault().getID())) {
			TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
		}
	}

}
