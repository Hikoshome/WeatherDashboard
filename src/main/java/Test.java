import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class Test {
    // 你的配置（不变）
    private static final String API_KEY = "37e8c957eb564290bee80089204d3346";
    private static final String API_HOST = "pk3yfrxawa.re.qweatherapi.com";

    // 大连经纬度（你城市 101070201 对应的坐标）
    private static final String LAT = "38.91";
    private static final String LON = "121.61";

    public static void main(String[] args) {
        OkHttpClient client = new OkHttpClient();

        // 【官方接口】空气质量每日预报 airDaily → /airquality/v1/daily
        String url = "https://" + API_HOST + "/airquality/v1/daily/" + LAT + "/" + LON;

        // 按你给的 curl 格式：Bearer Token 认证
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + API_KEY)
                .header("Accept-Encoding", "identity") // 解决乱码
                .build();

        try (Response response = client.newCall(request).execute()) {
            System.out.println("===== 空气质量每日预报（3天） =====");
            System.out.println("HTTP状态码: " + response.code());
            System.out.println("返回数据: " + response.body().string());
        } catch (Exception e) {
            System.out.println("请求异常: " + e.getMessage());
        }
    }
}