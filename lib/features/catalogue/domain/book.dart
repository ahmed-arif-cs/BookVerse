enum BookLanguage { en, ur }

enum BookFormat { epub, pdf, cbz }

class Book {
  Book({
    required this.id,
    required this.title,
    required List<String> authors,
    required this.language,
    required this.category,
    required this.description,
    required this.coverUrl,
    required this.format,
    required this.fileUrl,
    required this.fileSizeBytes,
    required this.checksum,
    required this.source,
    required this.license,
    required this.attribution,
    required this.permissionStatus,
    required this.addedAt,
    required this.downloadCount,
  }) : authors = List<String>.unmodifiable(authors);

  final String id;
  final String title;
  final List<String> authors;
  final BookLanguage language;
  final String category;
  final String description;
  final String? coverUrl;
  final BookFormat format;
  final String fileUrl;
  final int fileSizeBytes;
  final String checksum;
  final String source;
  final String license;
  final String attribution;
  final String permissionStatus;
  final DateTime addedAt;
  final int? downloadCount;

  String get authorLabel => authors.join(', ');

  bool get isFree {
    final String normalizedLicense = license.toLowerCase();
    return normalizedLicense.contains('free') ||
        normalizedLicense.contains('public domain') ||
        normalizedLicense.contains('creative commons');
  }

  bool get isPublicDomain => license.toLowerCase().contains('public domain');

  factory Book.fromJson(Map<String, Object?> json) {
    return Book(
      id: _requiredString(json, 'id'),
      title: _requiredString(json, 'title'),
      authors: _requiredStringList(json, 'authors'),
      language: _parseEnum<BookLanguage>(
        _requiredString(json, 'language'),
        BookLanguage.values,
        'language',
      ),
      category: _requiredString(json, 'category'),
      description: _requiredString(json, 'description'),
      coverUrl: _optionalString(json, 'coverUrl'),
      format: _parseEnum<BookFormat>(
        _requiredString(json, 'format'),
        BookFormat.values,
        'format',
      ),
      fileUrl: _requiredString(json, 'fileUrl'),
      fileSizeBytes: _requiredInt(json, 'fileSizeBytes'),
      checksum: _requiredString(json, 'checksum'),
      source: _requiredString(json, 'source'),
      license: _requiredString(json, 'license'),
      attribution: _requiredString(json, 'attribution'),
      permissionStatus: _requiredString(json, 'permissionStatus'),
      addedAt: _requiredDateTime(json, 'addedAt'),
      downloadCount: _optionalInt(json, 'downloadCount'),
    );
  }

  Map<String, Object?> toJson() => <String, Object?>{
    'id': id,
    'title': title,
    'authors': authors,
    'language': language.name,
    'category': category,
    'description': description,
    'coverUrl': coverUrl,
    'format': format.name,
    'fileUrl': fileUrl,
    'fileSizeBytes': fileSizeBytes,
    'checksum': checksum,
    'source': source,
    'license': license,
    'attribution': attribution,
    'permissionStatus': permissionStatus,
    'addedAt': addedAt.toIso8601String(),
    'downloadCount': downloadCount,
  };
}

String _requiredString(Map<String, Object?> json, String key) {
  final Object? value = json[key];
  if (value is! String || value.trim().isEmpty) {
    throw FormatException('Missing or invalid required field: $key');
  }
  return value;
}

String? _optionalString(Map<String, Object?> json, String key) {
  final Object? value = json[key];
  if (value == null) {
    return null;
  }
  if (value is! String) {
    throw FormatException('Invalid optional field: $key');
  }
  return value;
}

int _requiredInt(Map<String, Object?> json, String key) {
  final Object? value = json[key];
  if (value is! int || value < 0) {
    throw FormatException('Missing or invalid required field: $key');
  }
  return value;
}

int? _optionalInt(Map<String, Object?> json, String key) {
  final Object? value = json[key];
  if (value == null) {
    return null;
  }
  if (value is! int || value < 0) {
    throw FormatException('Invalid optional field: $key');
  }
  return value;
}

DateTime _requiredDateTime(Map<String, Object?> json, String key) {
  final Object? value = json[key];
  if (value is! String) {
    throw FormatException('Missing or invalid required field: $key');
  }
  final DateTime? parsed = DateTime.tryParse(value);
  if (parsed == null) {
    throw FormatException('Invalid date field: $key');
  }
  return parsed;
}

List<String> _requiredStringList(Map<String, Object?> json, String key) {
  final Object? value = json[key];
  if (value is! List<Object?> ||
      value.isEmpty ||
      value.any((Object? item) => item is! String || item.trim().isEmpty)) {
    throw FormatException('Missing or invalid required field: $key');
  }
  return value.cast<String>();
}

T _parseEnum<T extends Enum>(String value, List<T> values, String key) {
  for (final T candidate in values) {
    if (candidate.name == value) {
      return candidate;
    }
  }
  throw FormatException('Invalid value for $key: $value');
}
