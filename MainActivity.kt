override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    try {
        setContentView(R.layout.activity_main)
        val permission = android.Manifest.permission.SEND_SMS
        if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(permission), 101)
        }
    } catch (e: Exception) {
        android.widget.Toast.makeText(this, "Init error: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
    }
}
