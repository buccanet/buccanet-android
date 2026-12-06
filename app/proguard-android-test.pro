# The test APK of the storeScreens build, which R8 shrinks as it shrinks the app it tests.

# AndroidX Test names Error Prone's annotations, whose compiler alone reads javax.lang.model.
-dontwarn javax.lang.model.element.Modifier
