import 'package:bookverse/app/app.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  testWidgets('shows the BookVerse placeholder', (WidgetTester tester) async {
    await tester.pumpWidget(const ProviderScope(child: BookVerseApp()));
    await tester.pumpAndSettle();

    expect(find.text('BookVerse'), findsOneWidget);
  });
}
