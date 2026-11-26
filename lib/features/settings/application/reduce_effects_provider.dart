import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';

final AsyncNotifierProvider<ReduceEffectsController, bool>
reduceEffectsProvider = AsyncNotifierProvider<ReduceEffectsController, bool>(
  ReduceEffectsController.new,
);

class ReduceEffectsController extends AsyncNotifier<bool> {
  static const String _preferenceKey = 'reduce_effects';

  @override
  Future<bool> build() async {
    try {
      final SharedPreferences preferences =
          await SharedPreferences.getInstance();
      return preferences.getBool(_preferenceKey) ?? false;
    } catch (error, stackTrace) {
      Error.throwWithStackTrace(error, stackTrace);
    }
  }

  Future<void> setEnabled(bool enabled) async {
    try {
      final SharedPreferences preferences =
          await SharedPreferences.getInstance();
      final bool saved = await preferences.setBool(_preferenceKey, enabled);
      if (!saved) {
        throw StateError('Could not save the Reduce effects preference.');
      }
      state = AsyncData<bool>(enabled);
    } catch (error, stackTrace) {
      state = AsyncError<bool>(error, stackTrace);
    }
  }
}
