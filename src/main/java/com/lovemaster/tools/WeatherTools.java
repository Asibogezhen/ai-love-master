package com.lovemaster.tools;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.lovemaster.config.LoveMasterProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class WeatherTools {

    private static final Logger log = LoggerFactory.getLogger(WeatherTools.class);
    private static final String API_HOST = "https://kw5ctx436f.re.qweatherapi.com";

    private final String apiKey;

    public WeatherTools(LoveMasterProperties properties) {
        this.apiKey = properties.hefeng() != null ? properties.hefeng().apiKey() : "";
    }

    @Tool(description = "查询指定城市的实时天气（仅限今天此刻），包括温度、体感温度、天气状况、风向风力、湿度")
    public String getWeather(@ToolParam(description = "城市名称，如北京、上海、杭州") String city) {
        try {
            JSONObject geo = lookupCity(city);
            if (geo == null) return "未找到城市: " + city;
            String cityId = geo.getStr("id");
            String cityName = geo.getStr("name");

            HttpResponse weatherResp = HttpRequest.get(API_HOST + "/v7/weather/now")
                    .header("X-QW-Api-Key", apiKey)
                    .form("location", cityId)
                    .execute();
            JSONObject now = JSONUtil.parseObj(weatherResp.body()).getJSONObject("now");
            if (now == null) return "获取天气数据失败";

            return String.format("%s 实时天气（此刻）：%s\n温度：%s°C（体感 %s°C）\n风向：%s 风力：%s级\n湿度：%s%%",
                    cityName,
                    now.getStr("text"),
                    now.getStr("temp"),
                    now.getStr("feelsLike"),
                    now.getStr("windDir"),
                    now.getStr("windScale"),
                    now.getStr("humidity"));
        } catch (Exception e) {
            log.error("天气查询失败", e);
            return "天气查询失败: " + e.getMessage();
        }
    }

    @Tool(description = "查询指定城市未来多天的天气预报（每日天气、温度范围、风力等）。用户问「明天/后天/这周天气」时必须调用此工具而非 getWeather")
    public String getWeatherForecast(
            @ToolParam(description = "城市名称，如北京、上海、杭州") String city,
            @ToolParam(description = "预报天数，默认3天，最多7天", required = false) Integer days) {
        try {
            JSONObject geo = lookupCity(city);
            if (geo == null) return "未找到城市: " + city;
            String cityId = geo.getStr("id");
            String cityName = geo.getStr("name");

            int n = days != null ? Math.max(3, Math.min(days, 7)) : 3;
            HttpResponse resp = HttpRequest.get(API_HOST + "/v7/weather/" + n + "d")
                    .header("X-QW-Api-Key", apiKey)
                    .form("location", cityId)
                    .execute();
            JSONArray daily = JSONUtil.parseObj(resp.body()).getJSONArray("daily");
            if (daily == null || daily.isEmpty()) return "获取预报数据失败";

            StringBuilder sb = new StringBuilder(cityName + " 未来" + n + "天天气预报：\n");
            for (int i = 0; i < Math.min(daily.size(), n); i++) {
                JSONObject d = daily.getJSONObject(i);
                sb.append(d.getStr("fxDate")).append("  ")
                        .append(d.getStr("textDay")).append(" / ").append(d.getStr("textNight"))
                        .append("  ").append(d.getStr("tempMin")).append("°C ~ ").append(d.getStr("tempMax")).append("°C")
                        .append("  风力").append(d.getStr("windScaleDay")).append("级\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("天气预报查询失败", e);
            return "天气预报查询失败: " + e.getMessage();
        }
    }

    private JSONObject lookupCity(String city) {
        HttpResponse geoResp = HttpRequest.get(API_HOST + "/geo/v2/city/lookup")
                .header("X-QW-Api-Key", apiKey)
                .form("location", city)
                .execute();
        JSONObject geoJson = JSONUtil.parseObj(geoResp.body());
        JSONArray location = geoJson.getJSONArray("location");
        if (location == null || location.isEmpty()) return null;
        return location.getJSONObject(0);
    }
}
