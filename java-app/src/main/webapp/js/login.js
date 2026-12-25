// Demo accounts on the login page: clicking a username fills in the form.
// A separate file, because the Content-Security-Policy blocks inline scripts.
document.querySelectorAll('[data-demo-user]').forEach(function (button) {
    button.addEventListener('click', function () {
        document.getElementById('username').value = button.getAttribute('data-demo-user');
        document.getElementById('password').value = 'demo1234';
        document.getElementById('sign-in').focus();
    });
});
