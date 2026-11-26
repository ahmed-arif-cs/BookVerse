import 'dart:io';

import 'package:drift/drift.dart';
import 'package:drift/native.dart';

part 'app_database.g.dart';

@DataClassName('CachedBookRow')
class Books extends Table {
  TextColumn get id => text()();

  TextColumn get title => text()();

  TextColumn get authors => text()();

  TextColumn get language => text()();

  TextColumn get category => text()();

  TextColumn get metadata => text()();

  @override
  Set<Column<Object>> get primaryKey => <Column<Object>>{id};
}

class Downloads extends Table {
  TextColumn get bookId => text()();

  TextColumn get status => text()();

  TextColumn get path => text().nullable()();

  IntColumn get sizeBytes => integer().withDefault(const Constant<int>(0))();

  TextColumn get checksum => text().nullable()();

  RealColumn get progress => real().withDefault(const Constant<double>(0))();

  TextColumn get error => text().nullable()();

  DateTimeColumn get updatedAt => dateTime()();

  @override
  Set<Column<Object>> get primaryKey => <Column<Object>>{bookId};
}

class Bookmarks extends Table {
  IntColumn get id => integer().autoIncrement()();

  TextColumn get bookId => text()();

  TextColumn get location =>
      text().withDefault(const Constant<String>('book'))();

  DateTimeColumn get createdAt => dateTime()();
}

class ReadingProgress extends Table {
  TextColumn get bookId => text()();

  TextColumn get location => text()();

  RealColumn get percentage => real().withDefault(const Constant<double>(0))();

  DateTimeColumn get updatedAt => dateTime()();

  @override
  Set<Column<Object>> get primaryKey => <Column<Object>>{bookId};
}

class ReadingHistory extends Table {
  IntColumn get id => integer().autoIncrement()();

  TextColumn get bookId => text()();

  DateTimeColumn get openedAt => dateTime()();
}

class ReadingLists extends Table {
  IntColumn get id => integer().autoIncrement()();

  TextColumn get name => text()();

  DateTimeColumn get createdAt => dateTime()();

  DateTimeColumn get updatedAt => dateTime()();
}

class ListItems extends Table {
  IntColumn get id => integer().autoIncrement()();

  IntColumn get listId => integer()();

  TextColumn get bookId => text()();

  DateTimeColumn get addedAt => dateTime()();
}

class Achievements extends Table {
  TextColumn get id => text()();

  DateTimeColumn get unlockedAt => dateTime().nullable()();

  RealColumn get progress => real().withDefault(const Constant<double>(0))();

  @override
  Set<Column<Object>> get primaryKey => <Column<Object>>{id};
}

@DriftDatabase(
  tables: <Type>[
    Books,
    Downloads,
    Bookmarks,
    ReadingProgress,
    ReadingHistory,
    ReadingLists,
    ListItems,
    Achievements,
  ],
)
class AppDatabase extends _$AppDatabase {
  AppDatabase([QueryExecutor? executor]) : super(executor ?? _memoryExecutor());

  AppDatabase.forFile(File file)
    : super(NativeDatabase.createInBackground(file));

  static QueryExecutor _memoryExecutor() => NativeDatabase.memory();

  @override
  int get schemaVersion => 1;

  @override
  MigrationStrategy get migration => MigrationStrategy(
    onCreate: (Migrator migrator) async {
      await migrator.createAll();
      await customStatement(
        'CREATE VIRTUAL TABLE books_fts USING fts5(book_id UNINDEXED, title, authors)',
      );
    },
    onUpgrade: (Migrator migrator, int from, int to) async {},
  );
}
