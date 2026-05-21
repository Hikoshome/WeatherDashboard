import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import java.io.IOException;

public class WeatherTest {
    // 你的 KEY
    private static final String API_KEY = "37e8c957eb564290bee80089204d3346";
    private static final String LOCATION = "101070201"; // 大连

    public static void main(String[] args) {
        OkHttpClient client = new OkHttpClient();

        // ✅ 用你 HTML 里的真实域名！！！
        String url = "https://pk3yfrxawa.re.qweatherapi.com/v7/weather/now"
                + "?location=" + LOCATION
                + "&key=" + API_KEY;

        Request request = new Request.Builder()
                .url(url)
                .build();

        try (Response response = client.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "无数据";
            System.out.println("响应码：" + response.code());
            System.out.println("返回数据：" + body);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}