$ErrorActionPreference = 'Stop'

$java = 'C:\Users\admin\.jdks\openjdk-22.0.2\bin\java.exe'
$cp = 'D:\Code\Flink-Pro\target\classes;D:\Code\Flink-Pro\target\dependency\*'
$log = 'D:\Code\Flink-Pro\logs-realtime.out.txt'

& $java '-Dfile.encoding=UTF-8' '-cp' $cp 'com.itheima.flinkpro.task.WeatherRealtimeStructuredTask' *> $log
