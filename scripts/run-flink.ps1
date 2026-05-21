$ErrorActionPreference = 'Stop'

$java = 'C:\Users\admin\.jdks\openjdk-22.0.2\bin\java.exe'
$cp = 'D:\Code\Flink-Pro\target\classes;D:\Code\Flink-Pro\target\dependency\*'
$log = 'D:\Code\Flink-Pro\logs-flink.out.txt'

& $java '-Dfile.encoding=UTF-8' '--add-opens=java.base/java.lang=ALL-UNNAMED' '--add-opens=java.base/java.util=ALL-UNNAMED' '-cp' $cp 'com.itheima.flinkpro.task.ProvinceWeatherAggregationJob' *> $log
