import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class Test02 {
    // 你的配置
    private static final String API_KEY = "37e8c957eb564290bee80089204d3346";
    private static final String CITY_ID = "101070201"; // 大连
    private static final String API_HOST = "pk3yfrxawa.re.qweatherapi.com";

    public static void main(String[] args) {
        OkHttpClient client = new OkHttpClient();

        // 1. 获取【天气预警】正常可用
        getWeatherWarning(client);

        // 2. 获取【天气生活指数】修复参数，正常可用
        getWeatherIndices(client);
    }

    /**
     * 1. 获取天气预警
     */
    private static void getWeatherWarning(OkHttpClient client) {
        System.out.println("===== 1. 天气预警 =====");
        String url = "https://" + API_HOST + "/v7/warning/now?key=" + API_KEY + "&location=" + CITY_ID;
        requestAndPrint(client, url);
    }

    /**
     * 2. 获取天气生活指数（修复参数：type=0 全部指数）
     */
    private static void getWeatherIndices(OkHttpClient client) {
        System.out.println("\n===== 2. 天气生活指数 =====");
        // 关键修复：参数名从 indices 改为 type
        String url = "https://" + API_HOST + "/v7/indices/1d?key=" + API_KEY + "&location=" + CITY_ID + "&type=0";
        requestAndPrint(client, url);
    }

    /**
     * 统一请求工具
     */
    private static void requestAndPrint(OkHttpClient client, String url) {
        try (Response response = client.newCall(new Request.Builder().url(url).build()).execute()) {
            System.out.println("HTTP状态码: " + response.code());
            String result = response.body().string();
            System.out.println("返回数据: " + result);
        } catch (Exception e) {
            System.out.println("请求异常: " + e.getMessage());
        }
    }
}