import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class Test03 {
    private static final String API_KEY = "37e8c957eb564290bee80089204d3346";
    private static final String CITY_ID = "101070201"; // 大连

    public static void main(String[] args) {
        OkHttpClient client = new OkHttpClient();
        // 和风付费版空气质量接口（需开通空气质量套餐）
        String url = "https://api.qweather.com/v7/air/now?key=" + API_KEY + "&location=" + CITY_ID;

        try (Response response = client.newCall(new Request.Builder().url(url).build()).execute()) {
            System.out.println("HTTP状态码: " + response.code());
            System.out.println("空气质量数据: " + response.body().string());
        } catch (Exception e) {
            System.out.println("请求异常: " + e.getMessage());
        }
    }
}