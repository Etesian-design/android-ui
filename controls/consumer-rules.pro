# EtesianControls restyles these by name (this library depends on neither AppCompat nor Material).
-keepnames class androidx.appcompat.widget.SwitchCompat
-keepclassmembers class * extends androidx.appcompat.widget.SwitchCompat {
    public void set*(...);
}
-keepclassmembers class androidx.appcompat.widget.SwitchCompat { public void set*(...); }
-keepnames class com.google.android.material.chip.Chip
-keepnames class com.google.android.material.textfield.TextInputLayout
-keepnames class com.google.android.material.button.MaterialButton
-keepclassmembers class androidx.appcompat.widget.AppCompat* { public void setSupport*(...); }
-keepclassmembers class com.google.android.material.checkbox.MaterialCheckBox { public void set*(...); }
-keepclassmembers class com.google.android.material.radiobutton.MaterialRadioButton { public void set*(...); }
