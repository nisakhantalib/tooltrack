<?php
declare(strict_types=1);

// Where the Java app and its REST API live. Override with environment variables when deploying.
return [
    'api_url' => getenv('TOOLTRACK_API_URL') ?: 'http://localhost:8080/tooltrack/api',
    'app_url' => getenv('TOOLTRACK_APP_URL') ?: 'http://localhost:8080/tooltrack/',
    'timezone' => 'Asia/Kuching',
];
