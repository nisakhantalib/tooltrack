<?php
declare(strict_types=1);

// Where the Java app and its REST API live. Override with environment variables when deploying.
return [
    'api_url' => getenv('TOOLTRACK_API_URL') ?: 'http://localhost:8080/tooltrack/api',
    'app_url' => getenv('TOOLTRACK_APP_URL') ?: 'http://localhost:8080/tooltrack/',
    'timezone' => 'Asia/Kuching',
    // Same values as the Java app: the key lets this module create work orders through the API,
    // and the secret lets it read the Java app's sign-in cookie. Neither is ever sent to the browser.
    'api_key' => getenv('TOOLTRACK_API_KEY') ?: (getenv('API_KEY') ?: ''),
    'session_secret' => getenv('SESSION_SECRET') ?: '',
];
