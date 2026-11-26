import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:logger/logger.dart';

import '../core/logging/app_logger.dart';

final Provider<Logger> appLoggerProvider = Provider<Logger>((ref) => appLogger);
